package uk.gov.justice.digital.hmpps.electronicmonitoringcrimematchingapi.document.application.parser

import org.assertj.core.api.Assertions.assertThat
import org.assertj.core.api.Assertions.assertThatThrownBy
import org.junit.jupiter.api.Test
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.ValueSource
import tools.jackson.databind.json.JsonMapper
import uk.gov.justice.digital.hmpps.electronicmonitoringcrimematchingapi.document.application.exception.InvalidRequestException
import uk.gov.justice.digital.hmpps.electronicmonitoringcrimematchingapi.document.domain.DocumentType
import uk.gov.justice.digital.hmpps.electronicmonitoringcrimematchingapi.document.domain.contextualreport.ContextualReportRequestParameters
import uk.gov.justice.digital.hmpps.electronicmonitoringcrimematchingapi.document.testutils.DocumentRequestParametersFixtures.givenContextualReportRequestParameters
import uk.gov.justice.digital.hmpps.electronicmonitoringcrimematchingapi.document.testutils.DocumentRequestParametersFixtures.givenRawContextualReportRequestParameters
import uk.gov.justice.digital.hmpps.electronicmonitoringcrimematchingapi.fixtures.signatureImage
import java.util.Base64

class DocumentRequestParameterParserTest {
  private val objectMapper = JsonMapper.builder()
    .findAndAddModules()
    .build()

  private val parser = DocumentRequestParameterParser(objectMapper)

  private val validParameters = givenRawContextualReportRequestParameters()

  @Test
  fun `it should parse contextual report parameters`() {
    val result = parser.parse(
      DocumentType.CONTEXTUAL_REPORT,
      validParameters,
    )

    assertThat(result).isEqualTo(
      givenContextualReportRequestParameters(),
    )
  }

  @Test
  fun `should accept an explicitly null signature`() {
    val parameters = givenRawContextualReportRequestParameters(mapOf("signatureImage" to null))
    assertThat(parser.parse(DocumentType.CONTEXTUAL_REPORT, parameters)).isEqualTo(givenContextualReportRequestParameters())
  }

  @ParameterizedTest
  @ValueSource(strings = ["png", "jpeg"])
  fun `should accept decodable signature images`(format: String) {
    val image = signatureImage(format)
    val parsed = parseSignature(image)
    assertThat(parsed.authorisingManager.signatureImage).isEqualTo(image)
  }

  @Test
  fun `should reject empty non-image unsupported and truncated signatures`() {
    val jpeg = signatureImage("jpeg")
    val invalidImages = listOf(
      byteArrayOf(),
      "not an image".toByteArray(),
      signatureImage("gif"),
      signatureImage().copyOf(33), // PNG header without any pixel data
      jpeg.copyOf(jpeg.size - 3), // JPEG decoder can recover pixels but warns of a premature end
    )
    invalidImages.forEach { image ->
      assertThatThrownBy { parseSignature(image) }
        .isInstanceOf(InvalidRequestException::class.java)
        .hasMessageContaining("authorisingManager.signatureImage")
    }
  }

  @Test
  fun `should limit decoded signature dimensions`() {
    assertThat(parseSignature(signatureImage(width = 4000, height = 4000)).authorisingManager.signatureImage).isNotNull()
    assertThatThrownBy { parseSignature(signatureImage(width = 4001, height = 4000)) }
      .isInstanceOf(InvalidRequestException::class.java)
      .hasMessageContaining("16 megapixels")
  }

  private fun parseSignature(image: ByteArray) = parser.parse(
    DocumentType.CONTEXTUAL_REPORT,
    givenRawContextualReportRequestParameters(mapOf("signatureImage" to Base64.getEncoder().encodeToString(image))),
  ) as ContextualReportRequestParameters

  @Test
  fun `should reject missing crime details`() {
    val parameters = validParameters - "crime"

    assertThatThrownBy {
      parser.parse(DocumentType.CONTEXTUAL_REPORT, parameters)
    }
      .isInstanceOf(InvalidRequestException::class.java)
      .hasMessage("Invalid parameters for document type CONTEXTUAL_REPORT")
  }

  @Test
  fun `should reject invalid report period`() {
    val parameters = validParameters + (
      "reportPeriod" to mapOf(
        "start" to "2026-10-03T08:00:00Z",
        "end" to "2026-10-02T08:00:00Z",
      )
      )

    assertThatThrownBy {
      parser.parse(DocumentType.CONTEXTUAL_REPORT, parameters)
    }
      .isInstanceOf(InvalidRequestException::class.java)
      .hasMessage("'reportPeriod.start' must be before 'reportPeriod.end'")
  }

  @Test
  fun `should reject empty position segments`() {
    val parameters = validParameters + ("positionSegments" to emptyList<Any>())

    assertThatThrownBy {
      parser.parse(DocumentType.CONTEXTUAL_REPORT, parameters)
    }
      .isInstanceOf(InvalidRequestException::class.java)
      .hasMessage("'positionSegments' must not be empty")
  }
}
