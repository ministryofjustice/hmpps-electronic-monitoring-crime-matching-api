package uk.gov.justice.digital.hmpps.electronicmonitoringcrimematchingapi.integration.wiremock

import com.github.tomakehurst.wiremock.WireMockServer
import com.github.tomakehurst.wiremock.client.WireMock.aResponse
import com.github.tomakehurst.wiremock.client.WireMock.equalTo
import com.github.tomakehurst.wiremock.client.WireMock.matchingJsonPath
import com.github.tomakehurst.wiremock.client.WireMock.post
import com.github.tomakehurst.wiremock.client.WireMock.postRequestedFor
import com.github.tomakehurst.wiremock.client.WireMock.urlEqualTo
import org.apache.commons.csv.CSVFormat
import org.apache.commons.csv.CSVParser
import org.assertj.core.api.Assertions.assertThat
import org.json.JSONObject
import java.util.Base64

class NotifyMockServer : WireMockServer(WIREMOCK_PORT) {
  companion object {
    private const val WIREMOCK_PORT = 8092
  }

  fun stubSendEmail() {
    stubFor(
      post(urlEqualTo("/notify/v2/notifications/email"))
        .willReturn(
          aResponse()
            .withStatus(201)
            .withHeader("Content-Type", "application/json")
            .withBody(
              """
              {
                "id": "00000000-0000-0000-0000-000000000001",
                "reference": "test-reference",
                "content": {
                  "body": "Test email body",
                  "from_email": "test@example.com",
                  "subject": "Test subject"
                },
                "template": {
                  "id": "00000000-0000-0000-0000-000000000002",
                  "version": 1,
                  "uri": "https://api.notifications.service.gov.uk/v2/template/test"
                },
                "one_click_unsubscribe_url": null,
                "sanitised_content": null
              }
              """.trimIndent(),
            ),
        ),
    )
  }

  fun verifyEmailSentTo(address: String, count: Int) = verify(
    count,
    postRequestedFor(urlEqualTo("/notify/v2/notifications/email"))
      .withRequestBody(matchingJsonPath("$.email_address", equalTo(address))),
  )

  fun verifyCsvAttachment(address: String, expectedCsv: String) {
    val requests = findAll(
      postRequestedFor(urlEqualTo("/notify/v2/notifications/email"))
        .withRequestBody(matchingJsonPath("$.email_address", equalTo(address))),
    )
    assertThat(requests).hasSize(1)

    val attachment = JSONObject(requests.single().bodyAsString)
      .getJSONObject("personalisation")
      .getJSONObject("linkToFile")

    val actualCsv = Base64.getDecoder()
      .decode(attachment.getString("file"))
      .toString(Charsets.UTF_8)

    assertThat(csvRecords(actualCsv)).isEqualTo(csvRecords(expectedCsv))
  }

  private fun csvRecords(csv: String): List<List<String>> = CSVParser.parse(csv, CSVFormat.DEFAULT).use { parser ->
    parser.records.map { it.toList() }
  }
}
