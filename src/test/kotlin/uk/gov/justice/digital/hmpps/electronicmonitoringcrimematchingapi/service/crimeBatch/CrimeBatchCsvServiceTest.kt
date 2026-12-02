package uk.gov.justice.digital.hmpps.electronicmonitoringcrimematchingapi.service.crimeBatch

import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.Arguments
import org.junit.jupiter.params.provider.MethodSource
import org.springframework.test.context.ActiveProfiles
import uk.gov.justice.digital.hmpps.electronicmonitoringcrimematchingapi.dto.CrimeRecordRequest
import uk.gov.justice.digital.hmpps.electronicmonitoringcrimematchingapi.helper.createCsvRow
import uk.gov.justice.digital.hmpps.electronicmonitoringcrimematchingapi.model.enums.CrimeBatchEmailAttachmentIngestionErrorType
import uk.gov.justice.digital.hmpps.electronicmonitoringcrimematchingapi.model.enums.CrimeType
import uk.gov.justice.digital.hmpps.electronicmonitoringcrimematchingapi.model.enums.PoliceForce
import uk.gov.justice.digital.hmpps.electronicmonitoringcrimematchingapi.model.validation.EmailAttachmentIngestionError
import java.time.LocalDateTime
import java.time.ZoneOffset
import kotlin.collections.listOf

@ActiveProfiles("test")
class CrimeBatchCsvServiceTest {
  private lateinit var service: CrimeBatchCsvService

  @BeforeEach
  fun setup() {
    service = CrimeBatchCsvService()
  }

  @Test
  fun `it should parse a valid crime`() {
    val crimeData = createCsvRow().byteInputStream()
    val parseResult = service.parseCsvFile(crimeData)

    assertThat(parseResult.records).isEqualTo(
      listOf(
        CrimeRecordRequest(
          policeForce = PoliceForce.METROPOLITAN,
          crimeTypeId = CrimeType.TOMV,
          batchId = "MPS20250126",
          crimeReference = "CRI00000001",
          crimeDateTimeFrom = LocalDateTime.of(2025, 1, 25, 8, 30).toInstant(ZoneOffset.UTC),
          crimeDateTimeTo = LocalDateTime.of(2025, 1, 25, 8, 30).toInstant(ZoneOffset.UTC),
          easting = null,
          northing = null,
          latitude = 54.73241,
          longitude = -1.38542,
          crimeText = "",
        ),
      ),
    )
    assertThat(parseResult.errors).hasSize(0)
    assertThat(parseResult.recordCount).isEqualTo(1)
    assertThat(parseResult.failedRecords).isEmpty()
  }

  @Test
  fun `it should retain original failed fields once per row`() {
    val invalidType = createCsvRow(crimeTypeId = " INVALID ", crimeReference = "invalid-type")
    val invalidDate = createCsvRow(
      crimeReference = "",
      crimeDateTimeFrom = " invalid date ",
      crimeText = "\"text, with \"\"quotes\"\"\nand a newline\"",
    )
    val input = listOf(invalidType, createCsvRow(), invalidDate).joinToString("\n")

    val parseResult = service.parseCsvFile(input.byteInputStream())

    assertThat(parseResult.recordCount).isEqualTo(3)
    assertThat(parseResult.records).hasSize(1)
    assertThat(parseResult.errors).hasSize(3)
    assertThat(parseResult.failedRecords).isEqualTo(
      listOf(
        invalidType.split(","),
        listOf(
          "Metropolitan", "TOMV", "crimeDesc", "MPS20250126", "", " invalid date ",
          "20250125083000", "", "", "54.732410000000002", "-1.38542", "WGS84",
          "text, with \"quotes\"\nand a newline",
        ),
      ),
    )
  }

  @Test
  fun `it should ignore an empty row`() {
    val crimeData = "".byteInputStream()
    val parseResult = service.parseCsvFile(crimeData)

    assertThat(parseResult.records).hasSize(0)
    assertThat(parseResult.errors).hasSize(0)
    assertThat(parseResult.recordCount).isEqualTo(0)
    assertThat(parseResult.failedRecords).isEmpty()
  }

  @Test
  fun `it should not parse a row with too few columns`() {
    val crimeData = ",,".byteInputStream()
    val parseResult = service.parseCsvFile(crimeData)

    assertThat(parseResult.records).hasSize(0)
    assertThat(parseResult.errors).isEqualTo(
      listOf(
        EmailAttachmentIngestionError(
          rowNumber = 1,
          crimeReference = null,
          crimeTypeId = null,
          errorType = CrimeBatchEmailAttachmentIngestionErrorType.INVALID_COLUMN_COUNT,
          field = null,
        ),
      ),
    )
    assertThat(parseResult.recordCount).isEqualTo(1)
    assertThat(parseResult.failedRecords).isEqualTo(listOf(listOf("", "", "")))
  }

  @Test
  fun `it should not parse a row with too many columns`() {
    val crimeData = ",,,,,,,,,,,,,".byteInputStream()
    val parseResult = service.parseCsvFile(crimeData)

    assertThat(parseResult.records).hasSize(0)
    assertThat(parseResult.errors).isEqualTo(
      listOf(
        EmailAttachmentIngestionError(
          rowNumber = 1,
          crimeReference = null,
          crimeTypeId = null,
          errorType = CrimeBatchEmailAttachmentIngestionErrorType.INVALID_COLUMN_COUNT,
          field = null,
        ),
      ),
    )
    assertThat(parseResult.recordCount).isEqualTo(1)
    assertThat(parseResult.failedRecords).isEqualTo(listOf(List(14) { "" }))
  }

  @ParameterizedTest(name = "it should parse all valid police forces - {0} -> {1}")
  @MethodSource("policeForceValues")
  fun `it should parse all valid police forces`(csvValue: String, enumValue: PoliceForce) {
    val crimeData = createCsvRow(policeForce = csvValue, batchId = enumValue.code + "20250109").byteInputStream()
    val parseResult = service.parseCsvFile(crimeData)

    assertThat(parseResult.records).hasSize(1)
    assertThat(parseResult.records[0].policeForce).isEqualTo(enumValue)
    assertThat(parseResult.errors).hasSize(0)
    assertThat(parseResult.recordCount).isEqualTo(1)
  }

  @Test
  fun `it should parse a valid police force preceded by a byte order mark`() {
    val pfa = (
      byteArrayOf(
        0xEF.toByte(),
        0xBB.toByte(),
        0xBF.toByte(),
      ) + "Hertfordshire".toByteArray(Charsets.UTF_8)
      ).toString(Charsets.UTF_8)
    val crimeData = createCsvRow(policeForce = pfa, batchId = "HRT20250109").byteInputStream()
    val parseResult = service.parseCsvFile(crimeData)

    assertThat(parseResult.records).hasSize(1)
    assertThat(parseResult.records[0].policeForce).isEqualTo(PoliceForce.HERTFORDSHIRE)
    assertThat(parseResult.errors).hasSize(0)
    assertThat(parseResult.recordCount).isEqualTo(1)
  }

  @Test
  fun `it should not parse an invalid police force`() {
    val crimeData = createCsvRow(policeForce = "invalid police force").byteInputStream()
    val parseResult = service.parseCsvFile(crimeData)

    assertThat(parseResult.records).hasSize(0)
    assertThat(parseResult.errors).isEqualTo(
      listOf(
        EmailAttachmentIngestionError(
          rowNumber = 1,
          crimeReference = "CRI00000001",
          crimeTypeId = CrimeType.TOMV,
          errorType = CrimeBatchEmailAttachmentIngestionErrorType.INVALID_POLICE_FORCE,
          field = "policeForce",
          value = "invalid police force",
        ),
      ),
    )
    assertThat(parseResult.recordCount).isEqualTo(1)
  }

  @ParameterizedTest(name = "it should parse all valid crime types - {0} -> {1}")
  @MethodSource("crimeTypeValues")
  fun `it should parse all valid crime types`(csvValue: String, enumValue: CrimeType) {
    val crimeData = createCsvRow(crimeTypeId = csvValue).byteInputStream()
    val parseResult = service.parseCsvFile(crimeData)

    assertThat(parseResult.records).hasSize(1)
    assertThat(parseResult.records[0].crimeTypeId).isEqualTo(enumValue)
    assertThat(parseResult.errors).hasSize(0)
    assertThat(parseResult.recordCount).isEqualTo(1)
  }

  @Test
  fun `it should not parse an invalid crime type`() {
    val crimeData = createCsvRow(crimeTypeId = "invalid crime type").byteInputStream()
    val parseResult = service.parseCsvFile(crimeData)

    assertThat(parseResult.records).hasSize(0)
    assertThat(parseResult.errors).isEqualTo(
      listOf(
        EmailAttachmentIngestionError(
          rowNumber = 1,
          crimeReference = "CRI00000001",
          crimeTypeId = null,
          errorType = CrimeBatchEmailAttachmentIngestionErrorType.INVALID_CRIME_TYPE,
          field = "crimeType",
          value = "invalid crime type",
          policeForceArea = PoliceForce.METROPOLITAN,
        ),
      ),
    )
  }

  @Test
  fun `it should not parse an empty batch ID`() {
    val crimeData = createCsvRow(batchId = "").byteInputStream()
    val parseResult = service.parseCsvFile(crimeData)

    assertThat(parseResult.records).hasSize(0)
    assertThat(parseResult.errors).isEqualTo(
      listOf(
        EmailAttachmentIngestionError(
          rowNumber = 1,
          crimeReference = "CRI00000001",
          crimeTypeId = CrimeType.TOMV,
          errorType = CrimeBatchEmailAttachmentIngestionErrorType.MISSING_BATCH_ID,
          field = "batchId",
          policeForceArea = PoliceForce.METROPOLITAN,
        ),
      ),
    )
    assertThat(parseResult.recordCount).isEqualTo(1)
  }

  @Test
  fun `it should not parse an invalid Police Force in batch ID`() {
    val crimeData = createCsvRow(batchId = "MPS20250101", policeForce = PoliceForce.BEDFORDSHIRE.identifier).byteInputStream()
    val parseResult = service.parseCsvFile(crimeData)

    assertThat(parseResult.records).hasSize(0)
    assertThat(parseResult.errors).isEqualTo(
      listOf(
        EmailAttachmentIngestionError(
          rowNumber = 1,
          crimeReference = "CRI00000001",
          crimeTypeId = CrimeType.TOMV,
          errorType = CrimeBatchEmailAttachmentIngestionErrorType.INVALID_BATCH_ID_FORMAT,
          field = "batchId",
          value = "MPS20250101",
          policeForceArea = PoliceForce.BEDFORDSHIRE,
        ),
      ),
    )
    assertThat(parseResult.recordCount).isEqualTo(1)
  }

  @ParameterizedTest(name = "it should parse valid batch id - {0}")
  @MethodSource("validBatchIds")
  fun `it should parse all valid batch ids`(batchId: String) {
    val crimeData = createCsvRow(batchId = batchId, policeForce = PoliceForce.AVON_AND_SOMERSET.identifier).byteInputStream()
    val parseResult = service.parseCsvFile(crimeData)

    assertThat(parseResult.records).hasSize(1)
    assertThat(parseResult.records[0].batchId).isEqualTo(batchId)
    assertThat(parseResult.errors).hasSize(0)
    assertThat(parseResult.recordCount).isEqualTo(1)
  }

  @Test
  fun `it should not parse an invalid date in batch ID`() {
    val crimeData = createCsvRow(batchId = "MPS20253001").byteInputStream()
    val parseResult = service.parseCsvFile(crimeData)

    assertThat(parseResult.records).hasSize(0)
    assertThat(parseResult.errors).isEqualTo(
      listOf(
        EmailAttachmentIngestionError(
          rowNumber = 1,
          crimeReference = "CRI00000001",
          crimeTypeId = CrimeType.TOMV,
          errorType = CrimeBatchEmailAttachmentIngestionErrorType.INVALID_BATCH_ID_DATE,
          field = "batchId",
          value = "MPS20253001",
          policeForceArea = PoliceForce.METROPOLITAN,
        ),
      ),
    )
    assertThat(parseResult.recordCount).isEqualTo(1)
  }

  @Test
  fun `it should not parse an invalid crime reference`() {
    val crimeData = createCsvRow(crimeReference = "").byteInputStream()
    val parseResult = service.parseCsvFile(crimeData)

    assertThat(parseResult.records).hasSize(0)
    assertThat(parseResult.errors).isEqualTo(
      listOf(
        EmailAttachmentIngestionError(
          rowNumber = 1,
          crimeReference = null,
          crimeTypeId = CrimeType.TOMV,
          errorType = CrimeBatchEmailAttachmentIngestionErrorType.MISSING_CRIME_REFERENCE,
          field = "crimeReference",
          policeForceArea = PoliceForce.METROPOLITAN,
        ),
      ),
    )
    assertThat(parseResult.recordCount).isEqualTo(1)
  }

  @Test
  fun `it should not parse crimes with duplicate crime references`() {
    val crimeData = listOf(
      createCsvRow(crimeReference = "valid_but_duplicate"),
      createCsvRow(crimeReference = "valid_but_duplicate"),
    ).joinToString("\n").byteInputStream()
    val parseResult = service.parseCsvFile(crimeData)

    assertThat(parseResult.records).hasSize(0)
    assertThat(parseResult.errors).isEqualTo(
      listOf(
        EmailAttachmentIngestionError(
          rowNumber = 1,
          crimeReference = "valid_but_duplicate",
          crimeTypeId = CrimeType.TOMV,
          errorType = CrimeBatchEmailAttachmentIngestionErrorType.DUPLICATE_CRIME_REFERENCE,
          field = "crimeReference",
          value = "valid_but_duplicate",
          policeForceArea = PoliceForce.METROPOLITAN,
        ),
        EmailAttachmentIngestionError(
          rowNumber = 2,
          crimeReference = "valid_but_duplicate",
          crimeTypeId = CrimeType.TOMV,
          errorType = CrimeBatchEmailAttachmentIngestionErrorType.DUPLICATE_CRIME_REFERENCE,
          field = "crimeReference",
          value = "valid_but_duplicate",
          policeForceArea = PoliceForce.METROPOLITAN,
        ),
      ),
    )
    assertThat(parseResult.recordCount).isEqualTo(2)
  }

  @Test
  fun `it should not parse crimes with duplicate crime references even if there is extra whitespace`() {
    val crimeData = listOf(
      createCsvRow(crimeReference = "valid_but_duplicate   "),
      createCsvRow(crimeReference = "   valid_but_duplicate"),
    ).joinToString("\n").byteInputStream()
    val parseResult = service.parseCsvFile(crimeData)

    assertThat(parseResult.records).hasSize(0)
    assertThat(parseResult.errors).isEqualTo(
      listOf(
        EmailAttachmentIngestionError(
          rowNumber = 1,
          crimeReference = "valid_but_duplicate",
          crimeTypeId = CrimeType.TOMV,
          errorType = CrimeBatchEmailAttachmentIngestionErrorType.DUPLICATE_CRIME_REFERENCE,
          field = "crimeReference",
          value = "valid_but_duplicate",
          policeForceArea = PoliceForce.METROPOLITAN,
        ),
        EmailAttachmentIngestionError(
          rowNumber = 2,
          crimeReference = "valid_but_duplicate",
          crimeTypeId = CrimeType.TOMV,
          errorType = CrimeBatchEmailAttachmentIngestionErrorType.DUPLICATE_CRIME_REFERENCE,
          field = "crimeReference",
          value = "valid_but_duplicate",
          policeForceArea = PoliceForce.METROPOLITAN,
        ),
      ),
    )
    assertThat(parseResult.recordCount).isEqualTo(2)
  }

  @Test
  fun `it should raise duplicate crime reference errors alongside other errors`() {
    val crimeData = listOf(
      createCsvRow(crimeReference = "valid_but_duplicate", batchId = ""),
      createCsvRow(crimeReference = "valid_but_duplicate"),
    ).joinToString("\n").byteInputStream()
    val parseResult = service.parseCsvFile(crimeData)

    assertThat(parseResult.records).hasSize(0)
    assertThat(parseResult.errors).isEqualTo(
      listOf(
        EmailAttachmentIngestionError(
          rowNumber = 1,
          crimeReference = "valid_but_duplicate",
          crimeTypeId = CrimeType.TOMV,
          errorType = CrimeBatchEmailAttachmentIngestionErrorType.MISSING_BATCH_ID,
          field = "batchId",
          policeForceArea = PoliceForce.METROPOLITAN,
        ),
        EmailAttachmentIngestionError(
          rowNumber = 1,
          crimeReference = "valid_but_duplicate",
          crimeTypeId = CrimeType.TOMV,
          errorType = CrimeBatchEmailAttachmentIngestionErrorType.DUPLICATE_CRIME_REFERENCE,
          field = "crimeReference",
          value = "valid_but_duplicate",
          policeForceArea = PoliceForce.METROPOLITAN,
        ),
        EmailAttachmentIngestionError(
          rowNumber = 2,
          crimeReference = "valid_but_duplicate",
          crimeTypeId = CrimeType.TOMV,
          errorType = CrimeBatchEmailAttachmentIngestionErrorType.DUPLICATE_CRIME_REFERENCE,
          field = "crimeReference",
          value = "valid_but_duplicate",
          policeForceArea = PoliceForce.METROPOLITAN,
        ),
      ),
    )
    assertThat(parseResult.recordCount).isEqualTo(2)
  }

  @Test
  fun `it should not raise duplicate crime reference errors alongside 'missing crime reference' errors`() {
    val crimeData = listOf(
      createCsvRow(crimeReference = ""),
      createCsvRow(crimeReference = ""),
    ).joinToString("\n").byteInputStream()
    val parseResult = service.parseCsvFile(crimeData)

    assertThat(parseResult.records).hasSize(0)
    assertThat(parseResult.errors).isEqualTo(
      listOf(
        EmailAttachmentIngestionError(
          rowNumber = 1,
          crimeReference = null,
          crimeTypeId = CrimeType.TOMV,
          errorType = CrimeBatchEmailAttachmentIngestionErrorType.MISSING_CRIME_REFERENCE,
          field = "crimeReference",
          policeForceArea = PoliceForce.METROPOLITAN,
        ),
        EmailAttachmentIngestionError(
          rowNumber = 2,
          crimeReference = null,
          crimeTypeId = CrimeType.TOMV,
          errorType = CrimeBatchEmailAttachmentIngestionErrorType.MISSING_CRIME_REFERENCE,
          field = "crimeReference",
          policeForceArea = PoliceForce.METROPOLITAN,
        ),
      ),
    )
    assertThat(parseResult.recordCount).isEqualTo(2)
  }

  @Test
  fun `it should not raise a duplicate crime reference error for records with an invalid column count`() {
    val crimeRowWithCrimeReferenceButInvalidColumnCount = ",,,valid_but_duplicate,,"
    val crimeData = listOf(
      createCsvRow(crimeReference = "valid_but_duplicate"),
      crimeRowWithCrimeReferenceButInvalidColumnCount,
    ).joinToString("\n").byteInputStream()
    val parseResult = service.parseCsvFile(crimeData)

    assertThat(parseResult.records).hasSize(1)
    assertThat(parseResult.errors).isEqualTo(
      listOf(
        EmailAttachmentIngestionError(
          rowNumber = 2,
          crimeReference = null,
          crimeTypeId = null,
          errorType = CrimeBatchEmailAttachmentIngestionErrorType.INVALID_COLUMN_COUNT,
          field = null,
          policeForceArea = PoliceForce.UNKNOWN,
        ),
      ),
    )
    assertThat(parseResult.recordCount).isEqualTo(2)
  }

  @Test
  fun `it should not parse an invalid crime date from`() {
    val crimeData = createCsvRow(crimeDateTimeFrom = "").byteInputStream()
    val parseResult = service.parseCsvFile(crimeData)

    assertThat(parseResult.records).hasSize(0)
    assertThat(parseResult.errors).isEqualTo(
      listOf(
        EmailAttachmentIngestionError(
          rowNumber = 1,
          crimeReference = "CRI00000001",
          crimeTypeId = CrimeType.TOMV,
          errorType = CrimeBatchEmailAttachmentIngestionErrorType.INVALID_FROM_DATE_FORMAT,
          field = "dateFrom",
          value = "",
          policeForceArea = PoliceForce.METROPOLITAN,
        ),
      ),
    )
    assertThat(parseResult.recordCount).isEqualTo(1)
  }

  @Test
  fun `it should not parse an invalid crime date to`() {
    val crimeData = createCsvRow(crimeDateTimeTo = "").byteInputStream()
    val parseResult = service.parseCsvFile(crimeData)

    assertThat(parseResult.records).hasSize(0)
    assertThat(parseResult.errors).isEqualTo(
      listOf(
        EmailAttachmentIngestionError(
          rowNumber = 1,
          crimeReference = "CRI00000001",
          crimeTypeId = CrimeType.TOMV,
          errorType = CrimeBatchEmailAttachmentIngestionErrorType.INVALID_TO_DATE_FORMAT,
          field = "dateTo",
          value = "",
          policeForceArea = PoliceForce.METROPOLITAN,
        ),
      ),
    )
    assertThat(parseResult.recordCount).isEqualTo(1)
  }

  @Test
  fun `it should not parse a crime if dateTo is before dateFrom`() {
    val crimeData = createCsvRow(
      crimeDateTimeFrom = "20250225083000",
      crimeDateTimeTo = "20250125083000",
    ).byteInputStream()
    val parseResult = service.parseCsvFile(crimeData)

    assertThat(parseResult.records).hasSize(0)
    assertThat(parseResult.errors).isEqualTo(
      listOf(
        EmailAttachmentIngestionError(
          rowNumber = 1,
          crimeReference = "CRI00000001",
          crimeTypeId = CrimeType.TOMV,
          errorType = CrimeBatchEmailAttachmentIngestionErrorType.CRIME_DATE_TIME_TO_AFTER_FROM,
          field = "dateTo",
          value = "20250125083000",
          policeForceArea = PoliceForce.METROPOLITAN,
        ),
      ),
    )
    assertThat(parseResult.recordCount).isEqualTo(1)
  }

  @Test
  fun `it should not parse a crime if crime window exceeds 12 hours`() {
    val crimeData = createCsvRow(
      crimeDateTimeFrom = "20250125083000",
      crimeDateTimeTo = "20250325083000",
    ).byteInputStream()
    val parseResult = service.parseCsvFile(crimeData)

    assertThat(parseResult.records).hasSize(0)
    assertThat(parseResult.errors).isEqualTo(
      listOf(
        EmailAttachmentIngestionError(
          rowNumber = 1,
          crimeReference = "CRI00000001",
          crimeTypeId = CrimeType.TOMV,
          errorType = CrimeBatchEmailAttachmentIngestionErrorType.CRIME_DATE_TIME_EXCEEDS_WINDOW,
          field = "dateTo",
          value = "1416h 0m",
          policeForceArea = PoliceForce.METROPOLITAN,
        ),
      ),
    )
    assertThat(parseResult.recordCount).isEqualTo(1)
  }

  @Test
  fun `it should not parse a crime if crime window exceeds 12 hours but is less than 13 hours`() {
    val crimeData = createCsvRow(
      crimeDateTimeFrom = "20250125000000",
      crimeDateTimeTo = "20250125125900",
    ).byteInputStream()
    val parseResult = service.parseCsvFile(crimeData)

    assertThat(parseResult.records).hasSize(0)
    assertThat(parseResult.errors).isEqualTo(
      listOf(
        EmailAttachmentIngestionError(
          rowNumber = 1,
          crimeReference = "CRI00000001",
          crimeTypeId = CrimeType.TOMV,
          errorType = CrimeBatchEmailAttachmentIngestionErrorType.CRIME_DATE_TIME_EXCEEDS_WINDOW,
          field = "dateTo",
          value = "12h 59m",
          policeForceArea = PoliceForce.METROPOLITAN,
        ),
      ),
    )
    assertThat(parseResult.recordCount).isEqualTo(1)
  }

  @Test
  fun `it should return many errors if multiple fields are invalid`() {
    val crimeData = createCsvRow(
      policeForce = "invalid police force",
      crimeTypeId = "invalid crime type",
      crimeDateTimeFrom = "",
      crimeDateTimeTo = "",
    ).byteInputStream()
    val parseResult = service.parseCsvFile(crimeData)

    assertThat(parseResult.records).hasSize(0)
    assertThat(parseResult.errors).isEqualTo(
      listOf(
        EmailAttachmentIngestionError(
          rowNumber = 1,
          crimeReference = "CRI00000001",
          crimeTypeId = null,
          errorType = CrimeBatchEmailAttachmentIngestionErrorType.INVALID_POLICE_FORCE,
          field = "policeForce",
          value = "invalid police force",
          policeForceArea = PoliceForce.UNKNOWN,
        ),
        EmailAttachmentIngestionError(
          rowNumber = 1,
          crimeReference = "CRI00000001",
          crimeTypeId = null,
          errorType = CrimeBatchEmailAttachmentIngestionErrorType.INVALID_CRIME_TYPE,
          field = "crimeType",
          value = "invalid crime type",
          policeForceArea = PoliceForce.UNKNOWN,
        ),
        EmailAttachmentIngestionError(
          rowNumber = 1,
          crimeReference = "CRI00000001",
          crimeTypeId = null,
          errorType = CrimeBatchEmailAttachmentIngestionErrorType.INVALID_FROM_DATE_FORMAT,
          field = "dateFrom",
          value = "",
          policeForceArea = PoliceForce.UNKNOWN,
        ),
        EmailAttachmentIngestionError(
          rowNumber = 1,
          crimeReference = "CRI00000001",
          crimeTypeId = null,
          errorType = CrimeBatchEmailAttachmentIngestionErrorType.INVALID_TO_DATE_FORMAT,
          field = "dateTo",
          value = "",
          policeForceArea = PoliceForce.UNKNOWN,
        ),
      ),
    )
    assertThat(parseResult.recordCount).isEqualTo(1)
  }

  @Test
  fun `it should be possible to identify which row the error was on`() {
    val crimeData = listOf(
      createCsvRow(),
      createCsvRow(crimeReference = "CRI00000002", crimeTypeId = "invalid"),
      createCsvRow(crimeReference = "CRI00000003", crimeDateTimeFrom = "invalid"),
    ).joinToString("\n").byteInputStream()
    val parseResult = service.parseCsvFile(crimeData)

    assertThat(parseResult.records).hasSize(1)
    assertThat(parseResult.errors).isEqualTo(
      listOf(
        EmailAttachmentIngestionError(
          rowNumber = 2,
          crimeReference = "CRI00000002",
          crimeTypeId = null,
          errorType = CrimeBatchEmailAttachmentIngestionErrorType.INVALID_CRIME_TYPE,
          field = "crimeType",
          value = "invalid",
          policeForceArea = PoliceForce.METROPOLITAN,
        ),
        EmailAttachmentIngestionError(
          rowNumber = 3,
          crimeReference = "CRI00000003",
          crimeTypeId = CrimeType.TOMV,
          errorType = CrimeBatchEmailAttachmentIngestionErrorType.INVALID_FROM_DATE_FORMAT,
          field = "dateFrom",
          value = "invalid",
          policeForceArea = PoliceForce.METROPOLITAN,
        ),
      ),
    )
    assertThat(parseResult.recordCount).isEqualTo(3)
  }

  @Test
  fun `it should not parse when multiple location data types are provided`() {
    val crimeData = createCsvRow(easting = "1", northing = "1", latitude = "50", longitude = "1").byteInputStream()
    val parseResult = service.parseCsvFile(crimeData)
    assertThat(parseResult.records).hasSize(0)

    assertThat(parseResult.errors).contains(
      EmailAttachmentIngestionError(
        rowNumber = 1,
        crimeReference = "CRI00000001",
        crimeTypeId = CrimeType.TOMV,
        errorType = CrimeBatchEmailAttachmentIngestionErrorType.MULTIPLE_LOCATION_DATA_TYPES,
        field = "easting",
        policeForceArea = PoliceForce.METROPOLITAN,
      ),
    )
    assertThat(parseResult.recordCount).isEqualTo(1)
  }

  @ParameterizedTest(name = "easting={0}, northing={1}, lat={2}, long={3}, field={4}, errorType={5}, value={6}")
  @MethodSource("invalidLocationValues")
  fun `it should not parse invalid location data`(
    easting: String,
    northing: String,
    latitude: String,
    longitude: String,
    field: String?,
    errorType: CrimeBatchEmailAttachmentIngestionErrorType,
    value: String?,
  ) {
    val crimeData = createCsvRow(easting = easting, northing = northing, latitude = latitude, longitude = longitude).byteInputStream()
    val parseResult = service.parseCsvFile(crimeData)
    assertThat(parseResult.records).hasSize(0)
    assertThat(parseResult.errors).isEqualTo(
      listOf(
        EmailAttachmentIngestionError(
          rowNumber = 1,
          crimeReference = "CRI00000001",
          crimeTypeId = CrimeType.TOMV,
          errorType = errorType,
          field = field,
          value = value,
          policeForceArea = PoliceForce.METROPOLITAN,
        ),
      ),
    )
    assertThat(parseResult.recordCount).isEqualTo(1)
  }

  companion object {
    @JvmStatic
    fun policeForceValues() = listOf(
      Arguments.of("AvonSomerset", PoliceForce.AVON_AND_SOMERSET),
      Arguments.of("Bedfordshire", PoliceForce.BEDFORDSHIRE),
      Arguments.of("Cheshire", PoliceForce.CHESHIRE),
      Arguments.of("CoLP", PoliceForce.CITY_OF_LONDON),
      Arguments.of("Cumbria", PoliceForce.CUMBRIA),
      Arguments.of("Derbyshire", PoliceForce.DERBYSHIRE),
      Arguments.of("Durham", PoliceForce.DURHAM),
      Arguments.of("Essex", PoliceForce.ESSEX),
      Arguments.of("Gloucestershire", PoliceForce.GLOUCESTERSHIRE),
      Arguments.of("Gwent", PoliceForce.GWENT),
      Arguments.of("Hampshire", PoliceForce.HAMPSHIRE),
      Arguments.of("Hertfordshire", PoliceForce.HERTFORDSHIRE),
      Arguments.of("Humberside", PoliceForce.HUMBERSIDE),
      Arguments.of("Kent", PoliceForce.KENT),
      Arguments.of("Metropolitan", PoliceForce.METROPOLITAN),
      Arguments.of("NorthWales", PoliceForce.NORTH_WALES),
      Arguments.of("Nottinghamshire", PoliceForce.NOTTINGHAMSHIRE),
      Arguments.of("Sussex", PoliceForce.SUSSEX),
      Arguments.of("WestMidlands", PoliceForce.WEST_MIDLANDS),
    )

    @JvmStatic
    fun crimeTypeValues() = listOf(
      Arguments.of("RB", CrimeType.RB),
      Arguments.of("BIAD", CrimeType.BIAD),
      Arguments.of("AB", CrimeType.AB),
      Arguments.of("BOTD", CrimeType.BOTD),
      Arguments.of("TOMV", CrimeType.TOMV),
      Arguments.of("TFP", CrimeType.TFP),
      Arguments.of("TFMV", CrimeType.TFMV),
    )

    @JvmStatic
    fun invalidLocationValues() = listOf(
      Arguments.of("-1", "1", "", "", "easting", CrimeBatchEmailAttachmentIngestionErrorType.INVALID_LOCATION_DATA_RANGE, "-1.0"),
      Arguments.of("700001", "1", "", "", "easting", CrimeBatchEmailAttachmentIngestionErrorType.INVALID_LOCATION_DATA_RANGE, "700001.0"),
      Arguments.of("1", "", "", "", "easting", CrimeBatchEmailAttachmentIngestionErrorType.DEPENDENT_LOCATION_DATA, "1"),
      Arguments.of("1", "-1", "", "", "northing", CrimeBatchEmailAttachmentIngestionErrorType.INVALID_LOCATION_DATA_RANGE, "-1.0"),
      Arguments.of("1", "1300001", "", "", "northing", CrimeBatchEmailAttachmentIngestionErrorType.INVALID_LOCATION_DATA_RANGE, "1300001.0"),
      Arguments.of("", "1", "", "", "northing", CrimeBatchEmailAttachmentIngestionErrorType.DEPENDENT_LOCATION_DATA, "1"),
      Arguments.of("", "", "62", "1", "latitude", CrimeBatchEmailAttachmentIngestionErrorType.INVALID_LOCATION_DATA_RANGE, "62.0"),
      Arguments.of("", "", "49", "1", "latitude", CrimeBatchEmailAttachmentIngestionErrorType.INVALID_LOCATION_DATA_RANGE, "49.0"),
      Arguments.of("", "", "50", "", "latitude", CrimeBatchEmailAttachmentIngestionErrorType.DEPENDENT_LOCATION_DATA, "50"),
      Arguments.of("", "", "50", "-9.0", "longitude", CrimeBatchEmailAttachmentIngestionErrorType.INVALID_LOCATION_DATA_RANGE, "-9.0"),
      Arguments.of("", "", "50", "3", "longitude", CrimeBatchEmailAttachmentIngestionErrorType.INVALID_LOCATION_DATA_RANGE, "3.0"),
      Arguments.of("", "", "", "1", "longitude", CrimeBatchEmailAttachmentIngestionErrorType.DEPENDENT_LOCATION_DATA, "1"),
      Arguments.of("", "", "", "", null, CrimeBatchEmailAttachmentIngestionErrorType.MISSING_LOCATION_DATA, null),
    )

    @JvmStatic
    fun validBatchIds() = listOf(
      Arguments.of("AVS20250101"),
      Arguments.of("AVS20250101-1"),
      Arguments.of("AVS20250101-R"),
      Arguments.of("AVS20250101-r"),
      Arguments.of("AVS20250101-A"),
      Arguments.of("AVS20250101-a"),
      Arguments.of("AVS20250101-1-R"),
      Arguments.of("AVS20250101-1-A"),
    )
  }
}
