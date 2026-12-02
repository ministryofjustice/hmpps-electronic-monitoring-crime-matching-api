package uk.gov.justice.digital.hmpps.electronicmonitoringcrimematchingapi.service.internal

import com.fasterxml.jackson.databind.ObjectMapper
import com.fasterxml.jackson.module.kotlin.readValue
import io.awspring.cloud.sqs.annotation.SqsListener
import org.slf4j.LoggerFactory
import org.springframework.stereotype.Service
import uk.gov.justice.digital.hmpps.electronicmonitoringcrimematchingapi.helpers.EmailData
import uk.gov.justice.digital.hmpps.electronicmonitoringcrimematchingapi.model.EmailIngestionOutcome
import uk.gov.justice.digital.hmpps.electronicmonitoringcrimematchingapi.model.EmailReceivedMessage
import uk.gov.justice.digital.hmpps.electronicmonitoringcrimematchingapi.model.ParseResult
import uk.gov.justice.digital.hmpps.electronicmonitoringcrimematchingapi.model.SqsMessage
import uk.gov.justice.digital.hmpps.electronicmonitoringcrimematchingapi.model.entity.CrimeBatchEmail
import uk.gov.justice.digital.hmpps.electronicmonitoringcrimematchingapi.model.entity.CrimeBatchEmailIngestionError
import uk.gov.justice.digital.hmpps.electronicmonitoringcrimematchingapi.model.entity.CrimeBatchIngestionAttempt
import uk.gov.justice.digital.hmpps.electronicmonitoringcrimematchingapi.model.enums.CrimeBatchEmailIngestionErrorType
import uk.gov.justice.digital.hmpps.electronicmonitoringcrimematchingapi.model.enums.IngestionStatus
import uk.gov.justice.digital.hmpps.electronicmonitoringcrimematchingapi.service.MatchingNotificationService
import uk.gov.justice.digital.hmpps.electronicmonitoringcrimematchingapi.service.crimeBatch.CrimeBatchCsvService
import uk.gov.justice.digital.hmpps.electronicmonitoringcrimematchingapi.service.crimeBatch.CrimeBatchEmailIngestionService

@Service
class EmailListener(
  private val mapper: ObjectMapper,
  private val s3Service: S3Service,
  private val crimeBatchCsvService: CrimeBatchCsvService,
  private val crimeBatchEmailIngestionService: CrimeBatchEmailIngestionService,
  private val emailNotificationService: EmailNotificationService,
  private val emailParserService: EmailParserService,
  private val matchingNotificationService: MatchingNotificationService,
  private val metricsService: MetricsService,
) {

  private val log = LoggerFactory.getLogger(this::class.java)

  @SqsListener("email", factory = "hmppsQueueContainerFactoryProxy")
  fun receiveEmailNotification(message: SqsMessage) {
    // Map message contents
    val emailReceivedMessage: EmailReceivedMessage = mapper.readValue(message.Message)

    // Get S3 details from message
    val messageId = message.MessageId
    val bucketName = emailReceivedMessage.receipt.action.bucketName
    val objectKey = emailReceivedMessage.receipt.action.objectKey

    // Get email file from S3
    val emailFile = s3Service.getObject(messageId, objectKey, bucketName)

    // Extract email details
    val emailData = emailFile.use { emailParserService.extractEmailData(it) }

    // Once basic email checks have completed, process the email contents
    val crimeBatchIngestionAttempt = crimeBatchEmailIngestionService.createCrimeBatchIngestionAttempt(bucketName, objectKey)
    val provisionalOutcome = processEmail(emailData, crimeBatchIngestionAttempt)
    val ingestionOutcome = crimeBatchEmailIngestionService.persistIngestion(
      crimeBatchIngestionAttempt,
      provisionalOutcome,
    )

    // Record ingestion outcome
    metricsService.recordOutcome(ingestionOutcome)

    try {
      matchingNotificationService.publishMatchingRequests()
    } catch (e: Exception) {
      // Failure is handled gracefully as part of the Publish Matching Outbox flow
      log.warn("Failed to complete Publish Matching on first attempt: ${e.message}", e)
    }

    try {
      emailNotificationService.sendEmails()
    } catch (e: Exception) {
      // Failure is handled gracefully as part of the Email Outbox flow
      log.warn("Failed to send notification emails on first attempt: ${e.message}", e)
    }
  }

  private fun processEmail(
    emailData: EmailData,
    crimeBatchIngestionAttempt: CrimeBatchIngestionAttempt,
  ): EmailIngestionOutcome {
    // Initialise crime batch email
    val crimeBatchEmail = crimeBatchEmailIngestionService.createCrimeBatchEmail(emailData, crimeBatchIngestionAttempt)
      .also { crimeBatchIngestionAttempt.crimeBatchEmail = it }

    validateAttachment(emailData)?.let {
      attachIngestionError(it, crimeBatchIngestionAttempt, crimeBatchEmail)
      return EmailIngestionOutcome(
        emailData = emailData,
        ingestionStatus = IngestionStatus.FAILED,
        errorType = it,
      )
    }

    // Parse csv rows
    val attachment = emailData.attachments.single()
    val parseResult = attachment.inputStream.use { crimeBatchCsvService.parseCsvFile(it) }

    val crimeBatchEmailAttachment = crimeBatchEmailIngestionService.createCrimeBatchEmailAttachment(
      attachment.name,
      parseResult.recordCount,
      crimeBatchEmail,
    )

    validateBatch(parseResult)?.let {
      crimeBatchEmail.crimeBatchEmailAttachments += crimeBatchEmailAttachment
      attachIngestionError(it, crimeBatchIngestionAttempt, crimeBatchEmail)
      return EmailIngestionOutcome(
        emailData = emailData,
        ingestionStatus = IngestionStatus.FAILED,
        errorType = it,
      )
    }

    val attachmentIngestionErrors = parseResult.errors.map { error ->
      crimeBatchEmailIngestionService.createCrimeBatchEmailAttachmentIngestionError(
        error,
        crimeBatchEmailAttachment,
      )
    }
    crimeBatchEmailAttachment.crimeBatchEmailAttachmentIngestionErrors += attachmentIngestionErrors

    crimeBatchEmail.crimeBatchEmailAttachments += crimeBatchEmailAttachment

    // Create batch if records present
    if (parseResult.records.isNotEmpty()) {
      val policeForce = parseResult.records.first().policeForce
      val status = if (parseResult.errors.isEmpty()) IngestionStatus.SUCCESSFUL else IngestionStatus.PARTIAL
      return EmailIngestionOutcome(
        policeForce = policeForce,
        errors = parseResult.errors,
        emailData = emailData,
        records = parseResult.records,
        failedRecords = parseResult.failedRecords,
        recordCount = parseResult.recordCount,
        ingestionStatus = status,
      )
    }

    return EmailIngestionOutcome(
      emailData = emailData,
      errors = parseResult.errors,
      recordCount = parseResult.recordCount,
      errorType = CrimeBatchEmailIngestionErrorType.ALL_RECORDS_FAILED,
      failedRecords = parseResult.failedRecords,
      ingestionStatus = IngestionStatus.ERROR,
    )
  }

  private fun validateAttachment(emailData: EmailData): CrimeBatchEmailIngestionErrorType? = when (emailData.attachments.size) {
    1 -> null
    0 -> CrimeBatchEmailIngestionErrorType.INVALID_ATTACHMENT
    else -> CrimeBatchEmailIngestionErrorType.INVALID_ATTACHMENT
  }

  private fun validateBatch(parseResult: ParseResult): CrimeBatchEmailIngestionErrorType? {
    val forces = parseResult.records.map { it.policeForce }.distinct()
    if (forces.size > 1) return CrimeBatchEmailIngestionErrorType.MULTIPLE_POLICE_FORCES

    val batchIds = parseResult.records.map { it.batchId }.distinct()
    if (batchIds.size > 1) return CrimeBatchEmailIngestionErrorType.MULTIPLE_BATCH_IDS

    return null
  }

  private fun attachIngestionError(
    errorType: CrimeBatchEmailIngestionErrorType,
    crimeBatchIngestionAttempt: CrimeBatchIngestionAttempt,
    crimeBatchEmail: CrimeBatchEmail,
  ) {
    val crimeBatchEmailIngestionError = CrimeBatchEmailIngestionError(
      errorType = errorType,
      crimeBatchEmail = crimeBatchEmail,
    )
    crimeBatchEmail.crimeBatchEmailIngestionError = crimeBatchEmailIngestionError
    crimeBatchIngestionAttempt.crimeBatchEmail = crimeBatchEmail
  }
}
