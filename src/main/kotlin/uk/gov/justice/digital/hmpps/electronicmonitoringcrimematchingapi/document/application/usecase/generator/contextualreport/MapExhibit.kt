package uk.gov.justice.digital.hmpps.electronicmonitoringcrimematchingapi.document.application.usecase.generator.contextualreport

import org.docx4j.openpackaging.packages.WordprocessingMLPackage

class MapExhibit(
  private val header: String,
  private val image: ByteArray,
  private val config: ContextualReportConfig,
) {
  private val tableBuilder = ReportTableBuilder()
  private val paragraphBuilder = ReportParagraphBuilder()

  fun addTo(document: WordprocessingMLPackage) {
    val table = tableBuilder.create(width = config.contentWidth)

    tableBuilder.addHeader(
      table = table,
      content = listOf(paragraphBuilder.create(header)),
      columns = 1,
    )

    val paragraph = paragraphBuilder.create("", centred = true)
    paragraph.content.add(document.createImageRun(image, header, header))

    tableBuilder.addRow(
      table = table,
      cells = listOf(
        listOf(
          paragraph,
        ),
      ),
    )

    document.mainDocumentPart.addObject(table)
  }
}
