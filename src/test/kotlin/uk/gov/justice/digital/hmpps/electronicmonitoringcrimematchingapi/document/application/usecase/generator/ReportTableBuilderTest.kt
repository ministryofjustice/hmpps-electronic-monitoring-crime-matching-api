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
  fun `it should preserve the full merged row width when equal column widths are rounded down`() {
    val table = builder.create(columns = 7, width = 8826)
    builder.addRow(table, cells = List(7) { emptyList() })
    builder.addRow(table, cells = listOf(emptyList()), columnSpan = 7)

    assertThat(table.tblGrid.gridCol.map { it.w.toLong() }).hasSize(7).containsOnly(1260L)
    val rows = table.content.map { XmlUtils.unwrap(it) as Tr }
    assertThat(rows[0].cellWidths()).hasSize(7).containsOnly(1260L)
    assertThat(rows[1].cellWidths()).containsExactly(8826L)
  }

  @Test
  fun `it should reject non-positive column counts`() {
    listOf(0, -1).forEach { columns ->
      assertThatThrownBy { builder.create(columns = columns, width = 3000) }
        .isInstanceOf(IllegalArgumentException::class.java)
        .hasMessage("Table must have at least one column")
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
