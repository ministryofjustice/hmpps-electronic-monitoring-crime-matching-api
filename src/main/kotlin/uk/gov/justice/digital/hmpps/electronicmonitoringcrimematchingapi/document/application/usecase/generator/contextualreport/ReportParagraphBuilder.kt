package uk.gov.justice.digital.hmpps.electronicmonitoringcrimematchingapi.document.application.usecase.generator.contextualreport

import org.docx4j.jaxb.Context
import org.docx4j.wml.BooleanDefaultTrue
import org.docx4j.wml.HpsMeasure
import org.docx4j.wml.JcEnumeration
import org.docx4j.wml.P
import org.docx4j.wml.UnderlineEnumeration

data class ReportTextSegment(
  val text: String,
  val bold: Boolean = false,
  val underlined: Boolean = false,
)

class ReportParagraphBuilder(
  private val keepWordsTogether: Boolean = false,
  private val font: String? = null,
) {
  private val factory = Context.getWmlObjectFactory()

  fun create(
    text: String,
    bold: Boolean = false,
    centred: Boolean = false,
    fontSize: Int? = null,
    colour: String? = null,
    spacingAfter: Int = 0,
  ): P = createParagraph(centred, spacingAfter).apply {
    content.add(createRun(text, bold, fontSize, colour))
  }

  fun create(
    segments: List<ReportTextSegment>,
    spacingAfter: Int = 0,
  ): P = createParagraph(centred = false, spacingAfter).apply {
    segments.forEach { segment ->
      content.add(
        createRun(
          text = segment.text,
          bold = segment.bold,
          underlined = segment.underlined,
        ),
      )
    }
  }

  private fun createParagraph(
    centred: Boolean,
    spacingAfter: Int,
  ) = factory.createP().apply {
    pPr = factory.createPPr().apply {
      if (keepWordsTogether) {
        // Word's wordWrap=false allows mid-word breaks; true keeps words together.
        wordWrap = BooleanDefaultTrue()
        suppressAutoHyphens = BooleanDefaultTrue()
      }
      jc = factory.createJc().apply {
        `val` = if (centred) JcEnumeration.CENTER else JcEnumeration.LEFT
      }

      spacing = factory.createPPrBaseSpacing().apply {
        before = 0.toBigInteger()
        after = spacingAfter.toBigInteger()
      }
    }
  }

  private fun createRun(
    text: String,
    bold: Boolean = false,
    fontSize: Int? = null,
    colour: String? = null,
    underlined: Boolean = false,
  ) = factory.createR().apply {
    rPr = factory.createRPr().apply {
      if (bold) {
        b = BooleanDefaultTrue()
      }
      if (underlined) {
        u = factory.createU().apply {
          `val` = UnderlineEnumeration.SINGLE
        }
      }
      font?.let {
        rFonts = factory.createRFonts().apply {
          ascii = it
          hAnsi = it
          eastAsia = it
          cs = it
        }
      }
      fontSize?.let {
        sz = HpsMeasure().apply {
          `val` = it.toBigInteger()
        }
        szCs = HpsMeasure().apply {
          `val` = it.toBigInteger()
        }
      }
      colour?.let {
        color = factory.createColor().apply {
          `val` = it
        }
      }
    }

    content.add(
      factory.createText().apply {
        value = text
        if (text.startsWith(' ') || text.endsWith(' ')) {
          space = "preserve"
        }
      },
    )
  }
}
