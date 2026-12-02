package uk.gov.justice.digital.hmpps.electronicmonitoringcrimematchingapi.document.application.usecase.generator.contextualreport

import org.docx4j.openpackaging.packages.WordprocessingMLPackage
import uk.gov.justice.digital.hmpps.electronicmonitoringcrimematchingapi.document.application.usecase.generator.DocumentPageCountUpdater
import uk.gov.justice.digital.hmpps.electronicmonitoringcrimematchingapi.document.domain.contextualreport.ContextualReportRequestParameters
import java.time.Instant

class ContextualReportWitnessStatement(
  private val createdAt: Instant,
  private val parameters: ContextualReportRequestParameters,
  private val config: ContextualReportConfig,
  private val exhibits: List<String>,
) {
  private val listBuilder = ReportListBuilder()
  private val paragraphBuilder = ReportParagraphBuilder()
  private val tableBuilder = ReportTableBuilder()

  private val title = "WITNESS STATEMENT"
  private val subtitle =
    "(CJ Act 1967, s.9; MC Act 1980, ss.5A (3) (a) and 5B; Criminal Procedure Rules 2005, Rule 27.1)"
  private val statementPrefix = "Statement Of:"
  private val occupationPrefix = "Occupation:"

  private val declarationAge = "Age: Over 18"

  private val declarationTextAfterPageCount = " pages, signed by me, " +
    "is true to the best of my knowledge and belief. I make it knowing that, if it is given in evidence, " +
    "I shall be liable to prosecution if I have willfully stated in it, " +
    "anything that I know to be false or do not believe to be true."

  private val statementIntro =
    "I am currently employed by the Ministry of Justice (MoJ) as a Manager " +
      "within the Electronic Monitoring Acquisitive Crime Hub (EMAC Hub)."

  private val statementDescription: List<ReportTextSegment>
    get() {
      val crime = this.parameters.crime
      val request = this.parameters.reportRequest
      val deviceWearer = this.parameters.deviceWearer

      return listOf(
        ReportTextSegment(
          "Further to the statement dated ${config.dateFormatter.format(crime.proximityAlertCreatedAt)} " +
            "regarding an allegation of ${crime.type} (Crime Reference No. ",
        ),
        ReportTextSegment(crime.reference, bold = true),
        ReportTextSegment("). On "),
        ReportTextSegment(config.dateFormatter.format(request.requestedAt), bold = true),
        ReportTextSegment(
          " the EMAC Hub received a request in connection with the above investigation for movement data for " +
            "${deviceWearer.name}, ${config.dateFormatter.format(deviceWearer.dateOfBirth)}. " +
            "The request required the following:",
        ),
      )
    }

  private val statementRequest: String
    get() {
      val name = parameters.deviceWearer.name
      val start = config.dateTimeFormatter.format(parameters.reportPeriod.start)
      val end = config.dateTimeFormatter.format(parameters.reportPeriod.end)

      return "Subject $name movements from $start to $end"
    }

  private val statementExhibitIntro = "As a result of this request, I further produce the following screen shot(s) " +
    "and data table which document the subject’s movements as requested above."

  fun addTo(
    document: WordprocessingMLPackage,
  ) {
    val table = tableBuilder.create(width = config.contentWidth, columns = 2)

    tableBuilder.addHeader(
      table = table,
      content = listOf(
        paragraphBuilder.create(
          title,
          bold = true,
          centred = true,
        ),
        paragraphBuilder.create(
          subtitle,
          centred = true,
        ),
      ),
      columns = 2,
    )

    tableBuilder.addRow(
      table = table,
      cells = listOf(
        listOf(
          paragraphBuilder.create(
            listOf(
              ReportTextSegment("$statementPrefix ${parameters.authorisingManager.name}", bold = true),
            ),
          ),
        ),
        listOf(
          paragraphBuilder.create(
            listOf(
              ReportTextSegment("$occupationPrefix ${parameters.authorisingManager.occupation}", bold = true),
            ),
          ),
        ),
      ),
    )

    tableBuilder.addRow(
      table = table,
      cells = listOf(
        declaration(document),
      ),
      columnSpan = 2,
    )

    tableBuilder.addRow(
      table = table,
      cells = listOf(
        statement(document),
      ),
      columnSpan = 2,
    )

    document.mainDocumentPart.addObject(table)
  }

  private fun declaration(document: WordprocessingMLPackage): List<Any> = listOf(
    paragraphBuilder.create(
      listOf(ReportTextSegment(declarationAge, bold = true)),
      spacingAfter = 120,
    ),
    paragraphBuilder.create(
      listOf(
        ReportTextSegment("This statement consisting of "),
        ReportTextSegment(DocumentPageCountUpdater.PLACEHOLDER, bold = true),
        ReportTextSegment(declarationTextAfterPageCount),
      ),
      spacingAfter = 120,
    ),
  ) + signature(document)

  private fun statement(
    document: WordprocessingMLPackage,
  ) = buildList {
    add(paragraphBuilder.create(statementIntro, spacingAfter = 120))
    add(paragraphBuilder.create(statementDescription))

    addAll(
      listBuilder.createNumberedList(
        document,
        listOf(statementRequest),
      ),
    )

    add(paragraphBuilder.create(statementExhibitIntro, spacingAfter = 120))

    addAll(
      listBuilder.createBulletedList(
        document,
        exhibits,
      ),
    )

    addAll(signature(document, statementSignature = true))
  }

  private fun signature(
    document: WordprocessingMLPackage,
    statementSignature: Boolean = false,
  ) = listOfNotNull(
    paragraphBuilder.create(
      if (statementSignature) "SIGNATURE:" else "Signature:",
      bold = statementSignature,
      spacingAfter = 120,
    ),
    parameters.authorisingManager.signatureImage?.let { image ->
      paragraphBuilder.create("").apply {
        content.add(document.createImageRun(image, "witness-signature", "Witness signature"))
      }
    },
    paragraphBuilder.create(
      listOf(ReportTextSegment(parameters.authorisingManager.name, bold = true)),
    ),
    paragraphBuilder.create(
      listOf(
        ReportTextSegment(
          "${if (statementSignature) "DATE" else "Dated"}: ${config.dateFormatter.format(createdAt)}",
          bold = true,
        ),
      ),
      spacingAfter = 120,
    ),
    paragraphBuilder.create(
      listOf(
        ReportTextSegment("Email: ", bold = true),
        ReportTextSegment("mojacquisitivecrimehub@justice.gov.uk", bold = true, underlined = true),
        ReportTextSegment(" (preferred communication method)", bold = true),
      ),
      spacingAfter = 120,
    ),
    paragraphBuilder.create(
      listOf(ReportTextSegment("Address: 102 Petty France, Westminster, London, SW1H 9AJ", bold = true)),
    ),
  )
}
