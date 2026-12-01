package uk.gov.justice.digital.hmpps.electronicmonitoringcrimematchingapi.document.application.usecase.generator.contextualreport

import org.docx4j.dml.wordprocessingDrawing.Inline
import org.docx4j.jaxb.Context
import org.docx4j.openpackaging.packages.WordprocessingMLPackage
import org.docx4j.openpackaging.parts.WordprocessingML.BinaryPartAbstractImage
import org.docx4j.wml.R

internal fun WordprocessingMLPackage.createImageRun(
  image: ByteArray,
  filenameHint: String,
  altText: String,
  bounds: ImageBounds? = null,
): R {
  val imagePart = BinaryPartAbstractImage.createImagePart(this, image)
  val drawingId = drawingPropsIdTracker.generateId()
  val pictureId = Math.toIntExact(drawingPropsIdTracker.generateId())
  val inline = imagePart.createImageInline(filenameHint, altText, drawingId, pictureId, false)
  bounds?.fit(inline)

  val factory = Context.getWmlObjectFactory()
  val drawing = factory.createDrawing().apply { anchorOrInline.add(inline) }
  return factory.createR().apply { content.add(drawing) }
}

internal class ImageBounds(private val maxWidthMm: Int, private val maxHeightMm: Int) {
  fun fit(inline: Inline) {
    val size = BinaryPartAbstractImage.CxCy.scaleToFit(
      inline.extent.cx.toDouble(),
      inline.extent.cy.toDouble(),
      maxWidthMm * EMUS_PER_MM,
      maxHeightMm * EMUS_PER_MM,
    )

    // Word stores the layout extent and the picture transform separately.
    for (extent in listOf(inline.extent, inline.graphic.graphicData.pic.spPr.xfrm.ext)) {
      extent.cx = size.cx.coerceAtLeast(1)
      extent.cy = size.cy.coerceAtLeast(1)
    }
  }

  private companion object {
    const val EMUS_PER_MM = 36_000.0
  }
}
