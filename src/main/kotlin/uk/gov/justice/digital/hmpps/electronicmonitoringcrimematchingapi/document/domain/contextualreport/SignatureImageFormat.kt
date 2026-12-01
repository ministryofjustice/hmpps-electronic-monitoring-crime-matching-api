package uk.gov.justice.digital.hmpps.electronicmonitoringcrimematchingapi.document.domain.contextualreport

import java.io.IOException
import javax.imageio.ImageIO
import javax.imageio.stream.MemoryCacheImageInputStream

internal enum class SignatureImageFormat(val contentType: String) {
  PNG("image/png"),
  JPEG("image/jpeg"),
  ;

  companion object {
    private const val MAX_MEGAPIXELS = 16
    const val REQUIREMENTS = "a decodable PNG or JPEG image of at most $MAX_MEGAPIXELS megapixels"

    fun fromContent(bytes: ByteArray): SignatureImageFormat? = MemoryCacheImageInputStream(bytes.inputStream()).use { input ->
      val reader = ImageIO.getImageReaders(input).asSequence().firstOrNull() ?: return null
      try {
        val format = entries.firstOrNull { it.name.equals(reader.formatName, ignoreCase = true) } ?: return null
        reader.setInput(input, true, true)
        // Check before allocating the decoded raster, regardless of compressed file size.
        if (reader.getWidth(0).toLong() * reader.getHeight(0) > MAX_MEGAPIXELS * 1_000_000L) return null

        var warned = false
        reader.addIIOReadWarningListener { _, _ -> warned = true }
        reader.read(0)
        format.takeUnless { warned }
      } catch (_: IOException) {
        null
      } catch (_: IllegalArgumentException) {
        null
      } finally {
        reader.dispose()
      }
    }
  }
}
