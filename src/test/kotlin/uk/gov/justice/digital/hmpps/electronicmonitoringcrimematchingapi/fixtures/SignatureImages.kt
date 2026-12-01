package uk.gov.justice.digital.hmpps.electronicmonitoringcrimematchingapi.fixtures

import java.awt.image.BufferedImage
import java.io.ByteArrayOutputStream
import javax.imageio.ImageIO

fun signatureImage(format: String = "png", width: Int = 2, height: Int = 1): ByteArray {
  val output = ByteArrayOutputStream()
  check(ImageIO.write(BufferedImage(width, height, BufferedImage.TYPE_BYTE_GRAY), format, output))
  return output.toByteArray()
}
