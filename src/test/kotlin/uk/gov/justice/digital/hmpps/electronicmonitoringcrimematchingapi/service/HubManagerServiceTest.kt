package uk.gov.justice.digital.hmpps.electronicmonitoringcrimematchingapi.service

import jakarta.validation.ValidationException
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import org.mockito.Mockito
import org.springframework.http.MediaType
import org.springframework.mock.web.MockMultipartFile
import uk.gov.justice.digital.hmpps.electronicmonitoringcrimematchingapi.repository.HubManagerRepository
import java.awt.image.BufferedImage
import java.io.ByteArrayOutputStream
import java.util.UUID
import javax.imageio.ImageIO

class HubManagerServiceTest {
  @Test
  fun `it rejects an unsupported image even when declared as PNG`() {
    val repository = Mockito.mock(HubManagerRepository::class.java)
    val service = HubManagerService(repository)
    val bytes = ByteArrayOutputStream().use { output ->
      check(ImageIO.write(BufferedImage(1, 1, BufferedImage.TYPE_INT_RGB), "gif", output))
      output.toByteArray()
    }
    val file = MockMultipartFile("signature", "signature.png", MediaType.IMAGE_PNG_VALUE, bytes)

    val exception = assertThrows<ValidationException> {
      service.updateHubManagerSignature(UUID.randomUUID(), file)
    }

    assertThat(exception.message).isEqualTo("Signature image has invalid file type image/png, only PNG and JPEG are supported")
    Mockito.verifyNoInteractions(repository)
  }
}
