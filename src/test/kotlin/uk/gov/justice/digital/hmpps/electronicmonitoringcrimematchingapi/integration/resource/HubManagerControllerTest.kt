package uk.gov.justice.digital.hmpps.electronicmonitoringcrimematchingapi.integration.resource

import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Nested
import org.junit.jupiter.api.Test
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.CsvSource
import org.junit.jupiter.params.provider.ValueSource
import org.skyscreamer.jsonassert.JSONAssert
import org.skyscreamer.jsonassert.JSONCompareMode
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.http.MediaType
import org.springframework.http.client.MultipartBodyBuilder
import org.springframework.test.context.ActiveProfiles
import org.springframework.web.reactive.function.BodyInserters
import uk.gov.justice.digital.hmpps.electronicmonitoringcrimematchingapi.integration.IntegrationTestBase
import uk.gov.justice.digital.hmpps.electronicmonitoringcrimematchingapi.integration.fixtures.createHubManager
import uk.gov.justice.digital.hmpps.electronicmonitoringcrimematchingapi.repository.HubManagerRepository
import uk.gov.justice.hmpps.kotlin.common.ErrorResponse
import java.awt.image.BufferedImage
import java.io.ByteArrayOutputStream
import java.nio.charset.StandardCharsets
import java.util.UUID
import javax.imageio.ImageIO

@ActiveProfiles("integration")
class HubManagerControllerTest : IntegrationTestBase() {
  val path = "/hub-managers"

  @Autowired
  lateinit var repo: HubManagerRepository

  @BeforeEach
  fun setup() {
    repo.deleteAll()
  }

  @Nested
  @DisplayName("GET /hub-managers")
  inner class GetHubManagers {
    @Test
    fun `it should return 401 if the request is not authenticated`() {
      webTestClient.get()
        .uri(path)
        .exchange()
        .expectStatus()
        .isUnauthorized
    }

    @Test
    fun `it should return a 403 if the client does not have a valid role`() {
      webTestClient.get()
        .uri(path)
        .headers(setAuthorisation(roles = listOf()))
        .exchange()
        .expectStatus()
        .isForbidden
    }

    @Test
    fun `it should return an empty list when no hub managers exist`() {
      val body = webTestClient.get()
        .uri(path)
        .headers(setAuthorisation(roles = listOf("ROLE_EM_CRIME_MATCHING__HUB_MANAGERS__RW")))
        .exchange()
        .expectStatus()
        .isOk
        .expectBody()
        .returnResult()
        .responseBody!!

      JSONAssert.assertEquals(
        "empty-list-response".loadJson(),
        String(body, StandardCharsets.UTF_8),
        JSONCompareMode.NON_EXTENSIBLE,
      )
    }

    @Test
    fun `it should return hub managers when they exist`() {
      repo.createHubManager(id = "48b83e4b-ea09-4ba7-8440-a7e5ed534cb4", name = "test manager 1", occupation = "occupation 1", hasSignature = true)
      repo.createHubManager(id = "5b13bcd6-3e87-40d8-918a-cbf3b1620516", name = "test manager 2", occupation = "occupation 2", hasSignature = true)
      repo.createHubManager(id = "a91734a6-f6d6-48ca-8bb5-4e56b3d50c1d", name = "test manager 3", occupation = "occupation 3", hasSignature = false)

      val body = webTestClient.get()
        .uri(path)
        .headers(setAuthorisation(roles = listOf("ROLE_EM_CRIME_MATCHING__HUB_MANAGERS__RW")))
        .exchange()
        .expectStatus()
        .isOk
        .expectBody()
        .returnResult()
        .responseBody!!

      JSONAssert.assertEquals(
        "get-hub-managers-response".loadJson(),
        String(body, StandardCharsets.UTF_8),
        JSONCompareMode.NON_EXTENSIBLE,
      )
    }

    @Test
    fun `it should only return hub managers with signatures`() {
      repo.createHubManager(id = "48b83e4b-ea09-4ba7-8440-a7e5ed534cb4", name = "test manager 1", occupation = "occupation 1", hasSignature = true)
      repo.createHubManager(id = "5b13bcd6-3e87-40d8-918a-cbf3b1620516", name = "test manager 2", occupation = "occupation 2", hasSignature = true)
      repo.createHubManager(id = "a91734a6-f6d6-48ca-8bb5-4e56b3d50c1d", name = "test manager 3", occupation = "occupation 3", hasSignature = false)

      val body = webTestClient.get()
        .uri("$path?hasSignature=true")
        .headers(setAuthorisation(roles = listOf("ROLE_EM_CRIME_MATCHING__HUB_MANAGERS__RW")))
        .exchange()
        .expectStatus()
        .isOk
        .expectBody()
        .returnResult()
        .responseBody!!

      JSONAssert.assertEquals(
        "get-hub-managers-with-signatures-response".loadJson(),
        String(body, StandardCharsets.UTF_8),
        JSONCompareMode.NON_EXTENSIBLE,
      )
    }
  }

  @Nested
  @DisplayName("POST /hub-managers")
  inner class CreateHubManager {
    @Test
    fun `it should return 401 if the request is not authenticated`() {
      webTestClient.post()
        .uri(path)
        .contentType(MediaType.APPLICATION_JSON)
        .bodyValue("create-hub-manager-request".loadJson())
        .exchange()
        .expectStatus()
        .isUnauthorized
    }

    @Test
    fun `it should return a 403 if the client does not have a valid role`() {
      webTestClient.post()
        .uri(path)
        .headers(setAuthorisation(roles = listOf()))
        .contentType(MediaType.APPLICATION_JSON)
        .bodyValue("create-hub-manager-request".loadJson())
        .exchange()
        .expectStatus()
        .isForbidden
    }

    @Test
    fun `it should create a hub manager`() {
      webTestClient.post()
        .uri(path)
        .headers(setAuthorisation(roles = listOf("ROLE_EM_CRIME_MATCHING__HUB_MANAGERS__RW")))
        .contentType(MediaType.APPLICATION_JSON)
        .bodyValue("create-hub-manager-request".loadJson())
        .exchange()
        .expectStatus()
        .isCreated
        .expectBody()
        .jsonPath("$.data.id").exists()
        .jsonPath("$.data.id").isNotEmpty
        .jsonPath("$.data.name").isEqualTo("test manager 1")

      assertThat(repo.findAll()).hasSize(1)
    }
  }

  @Nested
  @DisplayName("GET /hub-managers/{id}")
  inner class GetHubManager {
    @Test
    fun `it should return 401 if the request is not authenticated`() {
      webTestClient.get()
        .uri("$path/${UUID.randomUUID()}")
        .exchange()
        .expectStatus()
        .isUnauthorized
    }

    @Test
    fun `it should return a 403 if the client does not have a valid role`() {
      webTestClient.get()
        .uri("$path/${UUID.randomUUID()}")
        .headers(setAuthorisation(roles = listOf()))
        .exchange()
        .expectStatus()
        .isForbidden
    }

    @Test
    fun `it should return a 404 if the hub manager does not exist`() {
      val id = UUID.randomUUID()

      val response = webTestClient.get()
        .uri("$path/$id")
        .headers(setAuthorisation(roles = listOf("ROLE_EM_CRIME_MATCHING__HUB_MANAGERS__RW")))
        .exchange()
        .expectStatus()
        .isNotFound
        .expectBody(ErrorResponse::class.java)
        .returnResult()
        .responseBody!!

      assertThat(response).isEqualTo(
        ErrorResponse(
          status = 404,
          userMessage = "Not Found",
          developerMessage = "No hub manager found with id: $id",
        ),
      )
    }

    @Test
    fun `it should return a hub manager if it exists`() {
      repo.createHubManager(id = "48b83e4b-ea09-4ba7-8440-a7e5ed534cb4", name = "test manager 1", occupation = "occupation 1", hasSignature = false)

      val body = webTestClient.get()
        .uri("$path/48b83e4b-ea09-4ba7-8440-a7e5ed534cb4")
        .headers(setAuthorisation(roles = listOf("ROLE_EM_CRIME_MATCHING__HUB_MANAGERS__RW")))
        .exchange()
        .expectStatus()
        .isOk
        .expectBody()
        .returnResult()
        .responseBody!!

      JSONAssert.assertEquals(
        "get-hub-manager-response".loadJson(),
        String(body, StandardCharsets.UTF_8),
        JSONCompareMode.NON_EXTENSIBLE,
      )
    }
  }

  @Nested
  @DisplayName("DELETE /hub-managers/{id}")
  inner class DeleteHubManager {
    @Test
    fun `it should return 401 if the request is not authenticated`() {
      webTestClient.delete()
        .uri("$path/${UUID.randomUUID()}")
        .exchange()
        .expectStatus()
        .isUnauthorized
    }

    @Test
    fun `it should return a 403 if the client does not have a valid role`() {
      webTestClient.delete()
        .uri("$path/${UUID.randomUUID()}")
        .headers(setAuthorisation(roles = listOf()))
        .exchange()
        .expectStatus()
        .isForbidden
    }

    @Test
    fun `it should return a 204 if the hub manager does not exist`() {
      webTestClient.delete()
        .uri("$path/${UUID.randomUUID()}")
        .headers(setAuthorisation(roles = listOf("ROLE_EM_CRIME_MATCHING__HUB_MANAGERS__RW")))
        .exchange()
        .expectStatus()
        .isNoContent
    }

    @Test
    fun `it should delete a hub manager if it exists`() {
      repo.createHubManager(id = "48b83e4b-ea09-4ba7-8440-a7e5ed534cb4", name = "test manager 1", occupation = "occupation 1", hasSignature = false)

      webTestClient.delete()
        .uri("$path/48b83e4b-ea09-4ba7-8440-a7e5ed534cb4")
        .headers(setAuthorisation(roles = listOf("ROLE_EM_CRIME_MATCHING__HUB_MANAGERS__RW")))
        .exchange()
        .expectStatus()
        .isNoContent

      assertThat(repo.findAll()).hasSize(0)
    }
  }

  @Nested
  @DisplayName("GET /hub-managers/{id}/signature")
  inner class GetHubManagerSignature {
    @Test
    fun `it should return 401 if the request is not authenticated`() {
      webTestClient.get()
        .uri("$path/${UUID.randomUUID()}/signature")
        .exchange()
        .expectStatus()
        .isUnauthorized
    }

    @Test
    fun `it should return a 403 if the client does not have a valid role`() {
      webTestClient.get()
        .uri("$path/${UUID.randomUUID()}/signature")
        .headers(setAuthorisation(roles = listOf()))
        .exchange()
        .expectStatus()
        .isForbidden
    }

    @Test
    fun `it should return a 404 if the hub manager does not exist`() {
      val id = UUID.randomUUID()

      val response = webTestClient.get()
        .uri("$path/$id/signature")
        .headers(setAuthorisation(roles = listOf("ROLE_EM_CRIME_MATCHING__HUB_MANAGERS__RW")))
        .exchange()
        .expectStatus()
        .isNotFound
        .expectBody(ErrorResponse::class.java)
        .returnResult()
        .responseBody!!

      assertThat(response).isEqualTo(
        ErrorResponse(
          status = 404,
          userMessage = "Not Found",
          developerMessage = "No hub manager found with id: $id",
        ),
      )
    }

    @Test
    fun `it should return a 404 if the hub manager does not have a signature`() {
      repo.createHubManager(id = "48b83e4b-ea09-4ba7-8440-a7e5ed534cb4", name = "test manager 1", occupation = "occupation 1", hasSignature = false)

      val response = webTestClient.get()
        .uri("$path/48b83e4b-ea09-4ba7-8440-a7e5ed534cb4/signature")
        .headers(setAuthorisation(roles = listOf("ROLE_EM_CRIME_MATCHING__HUB_MANAGERS__RW")))
        .exchange()
        .expectStatus()
        .isNotFound
        .expectBody(ErrorResponse::class.java)
        .returnResult()
        .responseBody!!

      assertThat(response).isEqualTo(
        ErrorResponse(
          status = 404,
          userMessage = "Not Found",
          developerMessage = "No signature found for hub manager found with id: 48b83e4b-ea09-4ba7-8440-a7e5ed534cb4",
        ),
      )
    }

    @Test
    fun `it should return a signature if the hub manager has a signature`() {
      repo.createHubManager(id = "48b83e4b-ea09-4ba7-8440-a7e5ed534cb4", name = "test manager 1", occupation = "occupation 1", hasSignature = true)

      val body = webTestClient.get()
        .uri("$path/48b83e4b-ea09-4ba7-8440-a7e5ed534cb4/signature")
        .headers(setAuthorisation(roles = listOf("ROLE_EM_CRIME_MATCHING__HUB_MANAGERS__RW")))
        .exchange()
        .expectStatus()
        .isOk
        .expectHeader().contentType(MediaType.IMAGE_PNG)
        .expectBody(ByteArray::class.java)
        .returnResult()
        .responseBody!!

      assertThat(body).isNotEmpty()
      assertThat(body).isEqualTo("fake-signature-image".toByteArray())
    }
  }

  @Nested
  @DisplayName("PUT /hub-managers/{id}/signature")
  inner class UpdateHubManagerSignature {
    private fun imageBytes(format: String): ByteArray = ByteArrayOutputStream().use { out ->
      check(ImageIO.write(BufferedImage(1, 1, BufferedImage.TYPE_INT_RGB), format, out))
      out.toByteArray()
    }

    private fun multipartBody(bytes: ByteArray = imageBytes("png"), declaredType: MediaType = MediaType.IMAGE_PNG) = MultipartBodyBuilder().apply {
      part("signature", bytes)
        .filename("signature.${declaredType.subtype}")
        .contentType(declaredType)
    }.build()

    @Test
    fun `it should return 401 if the request is not authenticated`() {
      webTestClient.put()
        .uri("$path/${UUID.randomUUID()}/signature")
        .contentType(MediaType.MULTIPART_FORM_DATA)
        .body(BodyInserters.fromMultipartData(multipartBody()))
        .exchange()
        .expectStatus()
        .isUnauthorized
    }

    @Test
    fun `it should return a 403 if the client does not have a valid role`() {
      webTestClient.put()
        .uri("$path/${UUID.randomUUID()}/signature")
        .headers(setAuthorisation(roles = listOf()))
        .contentType(MediaType.MULTIPART_FORM_DATA)
        .body(BodyInserters.fromMultipartData(multipartBody()))
        .exchange()
        .expectStatus()
        .isForbidden
    }

    @Test
    fun `it should return a 404 if the hub manager does not exist`() {
      val id = UUID.randomUUID()

      val response = webTestClient.put()
        .uri("$path/$id/signature")
        .headers(setAuthorisation(roles = listOf("ROLE_EM_CRIME_MATCHING__HUB_MANAGERS__RW")))
        .contentType(MediaType.MULTIPART_FORM_DATA)
        .body(BodyInserters.fromMultipartData(multipartBody()))
        .exchange()
        .expectStatus()
        .isNotFound
        .expectBody(ErrorResponse::class.java)
        .returnResult()
        .responseBody!!

      assertThat(response).isEqualTo(
        ErrorResponse(
          status = 404,
          userMessage = "Not Found",
          developerMessage = "No hub manager found with id: $id",
        ),
      )
    }

    @ParameterizedTest
    @ValueSource(strings = ["png", "jpeg"])
    fun `it should update the hub manager's signature when the declared type matches`(format: String) {
      val manager = repo.createHubManager(id = "48b83e4b-ea09-4ba7-8440-a7e5ed534cb4", name = "test manager 1", occupation = "occupation 1", hasSignature = false)
      val bytes = imageBytes(format)
      val type = MediaType("image", format)

      webTestClient.put()
        .uri("$path/${manager.id}/signature")
        .headers(setAuthorisation(roles = listOf("ROLE_EM_CRIME_MATCHING__HUB_MANAGERS__RW")))
        .contentType(MediaType.MULTIPART_FORM_DATA)
        .body(BodyInserters.fromMultipartData(multipartBody(bytes, type)))
        .exchange()
        .expectStatus()
        .isOk

      val saved = repo.findById(manager.id).orElseThrow()
      assertThat(saved.signatureImage).isEqualTo(bytes)
      assertThat(saved.signatureImageContentType).isEqualTo(type.toString())
    }

    @ParameterizedTest
    @CsvSource("jpeg, png", "png, jpeg", "gif, png")
    fun `it should reject a mismatched declared type without replacing the signature`(actual: String, declared: String) {
      val manager = repo.createHubManager(id = "48b83e4b-ea09-4ba7-8440-a7e5ed534cb4", name = "test manager 1", occupation = "occupation 1", hasSignature = true)

      webTestClient.put()
        .uri("$path/${manager.id}/signature")
        .headers(setAuthorisation(roles = listOf("ROLE_EM_CRIME_MATCHING__HUB_MANAGERS__RW")))
        .contentType(MediaType.MULTIPART_FORM_DATA)
        .body(BodyInserters.fromMultipartData(multipartBody(imageBytes(actual), MediaType("image", declared))))
        .exchange()
        .expectStatus().isBadRequest
        .expectBody().jsonPath("$.developerMessage").isEqualTo("Signature image is image/$actual but was declared as image/$declared")

      val saved = repo.findById(manager.id).orElseThrow()
      assertThat(saved.signatureImage).isEqualTo(manager.signatureImage)
      assertThat(saved.signatureImageContentType).isEqualTo(manager.signatureImageContentType)
    }
  }
}
