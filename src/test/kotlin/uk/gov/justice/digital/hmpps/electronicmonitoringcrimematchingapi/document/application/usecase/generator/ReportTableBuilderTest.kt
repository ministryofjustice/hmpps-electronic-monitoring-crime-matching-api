package uk.gov.justice.digital.hmpps.electronicmonitoringcrimematchingapi.document.application.usecase.generator

import org.assertj.core.api.Assertions.assertThat
import org.assertj.core.api.Assertions.assertThatThrownBy
import org.docx4j.XmlUtils
import org.docx4j.wml.Tc
import org.docx4j.wml.Tr
import org.junit.jupiter.api.Test
import uk.gov.justice.digital.hmpps.electronicmonitoringcrimematchingapi.document.application.usecase.generator.contextualreport.ReportTableBuilder

class ReportTableBuilderTest {
  private val builder = ReportTableBuilder()

  @Test
  fun `it should keep equal column widths by default`() {
    val table = builder.create(columns = 2, width = 9026)
    builder.addRow(table, cells = listOf(emptyList(), emptyList()))
    builder.addRow(table, cells = listOf(emptyList()), columnSpan = 2)

    assertThat(table.tblGrid.gridCol.map { it.w.toLong() }).containsExactly(4513L, 4513L)
    val rows = table.content.map { XmlUtils.unwrap(it) as Tr }
    assertThat(rows[0].cellWidths()).containsExactly(4513L, 4513L)
    assertThat(rows[1].cellWidths()).containsExactly(9026L)
  }

  @Test
  fun `it should use the grid widths for cells spanning unequal columns`() {
    val table = builder.create(columns = 4, width = 10000, columnWidths = listOf(1000, 2000, 3000, 4000))
    builder.addRow(table, cells = List(4) { emptyList() })
    builder.addRow(table, cells = List(2) { emptyList() }, columnSpan = 2)
    builder.addRow(table, cells = listOf(emptyList()), columnSpan = 4)

    val rows = table.content.map { XmlUtils.unwrap(it) as Tr }
    assertThat(rows[0].cellWidths()).containsExactly(1000L, 2000L, 3000L, 4000L)
    assertThat(rows[1].cellWidths()).containsExactly(3000L, 7000L)
    assertThat(rows[2].cellWidths()).containsExactly(10000L)
  }

  @Test
  fun `it should reject invalid column widths`() {
    listOf(listOf(1000L), listOf(1000L, 1000L), listOf(0L, 3000L), listOf(-1000L, 4000L)).forEach { widths ->
      assertThatThrownBy { builder.create(columns = 2, width = 3000, columnWidths = widths) }
        .isInstanceOf(IllegalArgumentException::class.java)
        .hasMessage("Column widths must be positive, match the column count and sum to the table width")
    }
  }

  @Test
  fun `it should reject rows that do not span the grid`() {
    val table = builder.create(columns = 2, width = 3000)

    assertThatThrownBy { builder.addRow(table, cells = listOf(emptyList())) }
      .isInstanceOf(IllegalArgumentException::class.java)
      .hasMessage("Row cells must span all table columns")
  }

  private fun Tr.cellWidths(): List<Long> = content.map { (XmlUtils.unwrap(it) as Tc).tcPr.tcW.w.toLong() }
}
