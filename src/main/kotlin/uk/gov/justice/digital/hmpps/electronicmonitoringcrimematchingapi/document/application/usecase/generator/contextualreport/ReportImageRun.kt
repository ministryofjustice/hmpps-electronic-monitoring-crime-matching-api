package uk.gov.justice.digital.hmpps.electronicmonitoringcrimematchingapi.document.application.usecase.generator.contextualreport

import org.docx4j.jaxb.Context
import org.docx4j.openpackaging.packages.WordprocessingMLPackage
import org.docx4j.openpackaging.parts.WordprocessingML.BinaryPartAbstractImage
import org.docx4j.wml.R

internal fun WordprocessingMLPackage.createImageRun(image: ByteArray, filenameHint: String, altText: String): R {
  val imagePart = BinaryPartAbstractImage.createImagePart(this, image)
  val drawingId = drawingPropsIdTracker.generateId()
  val pictureId = Math.toIntExact(drawingPropsIdTracker.generateId())
  val inline = imagePart.createImageInline(filenameHint, altText, drawingId, pictureId, false)

  val factory = Context.getWmlObjectFactory()
  val drawing = factory.createDrawing().apply { anchorOrInline.add(inline) }
  return factory.createR().apply { content.add(drawing) }
}
