package app.odin.core.editor

/**
 * Operaciones puras sobre [Segment.Table] relativas a una celda `(rowIndex, colIndex)`.
 * `rowIndex == -1` representa la fila de encabezados; `0..rows.lastIndex` son las filas de datos.
 */
object TableOps {
    fun insertRowAbove(table: Segment.Table, rowIndex: Int): Segment.Table {
        val cols = maxOf(1, table.headers.size)
        val at = rowIndex.coerceIn(0, table.rows.size)
        val nextRows = table.rows.toMutableList().apply { add(at, List(cols) { "" }) }
        return rebuild(table.headers, table.alignments, nextRows, table)
    }

    fun insertRowBelow(table: Segment.Table, rowIndex: Int): Segment.Table {
        val cols = maxOf(1, table.headers.size)
        val at = (rowIndex + 1).coerceIn(0, table.rows.size)
        val nextRows = table.rows.toMutableList().apply { add(at, List(cols) { "" }) }
        return rebuild(table.headers, table.alignments, nextRows, table)
    }

    fun deleteRow(table: Segment.Table, rowIndex: Int): Segment.Table {
        if (rowIndex !in table.rows.indices) return table
        val nextRows = table.rows.toMutableList().apply { removeAt(rowIndex) }
        return rebuild(table.headers, table.alignments, nextRows, table)
    }

    fun insertColLeft(table: Segment.Table, colIndex: Int): Segment.Table {
        val at = colIndex.coerceIn(0, table.headers.size)
        val nextHeaders = table.headers.toMutableList().apply { add(at, "Columna") }
        val nextAligns = normAligns(table.alignments, table.headers.size).toMutableList().apply { add(at, TableAlign.NONE) }
        val nextRows = table.rows.map { r ->
            val padded = padRow(r, table.headers.size).toMutableList()
            padded.add(at, "")
            padded
        }
        return rebuild(nextHeaders, nextAligns, nextRows, table)
    }

    fun insertColRight(table: Segment.Table, colIndex: Int): Segment.Table {
        val at = (colIndex + 1).coerceIn(0, table.headers.size)
        val nextHeaders = table.headers.toMutableList().apply { add(at, "Columna") }
        val nextAligns = normAligns(table.alignments, table.headers.size).toMutableList().apply { add(at, TableAlign.NONE) }
        val nextRows = table.rows.map { r ->
            val padded = padRow(r, table.headers.size).toMutableList()
            padded.add(at, "")
            padded
        }
        return rebuild(nextHeaders, nextAligns, nextRows, table)
    }

    fun deleteCol(table: Segment.Table, colIndex: Int): Segment.Table {
        if (table.headers.size <= 1 || colIndex !in table.headers.indices) return table
        val nextHeaders = table.headers.toMutableList().apply { removeAt(colIndex) }
        val nextAligns = normAligns(table.alignments, table.headers.size).toMutableList().apply { removeAt(colIndex) }
        val nextRows = table.rows.map { r ->
            val padded = padRow(r, table.headers.size).toMutableList()
            padded.removeAt(colIndex)
            padded
        }
        return rebuild(nextHeaders, nextAligns, nextRows, table)
    }

    fun setAlign(table: Segment.Table, colIndex: Int, align: TableAlign): Segment.Table {
        if (colIndex !in table.headers.indices) return table
        val nextAligns = normAligns(table.alignments, table.headers.size).toMutableList().apply { set(colIndex, align) }
        return rebuild(table.headers, nextAligns, table.rows, table)
    }

    private fun normAligns(aligns: List<TableAlign>, cols: Int): List<TableAlign> =
        List(cols) { aligns.getOrElse(it) { TableAlign.NONE } }

    private fun padRow(row: List<String>, cols: Int): List<String> =
        if (row.size >= cols) row.take(cols) else row + List(cols - row.size) { "" }

    private fun rebuild(
        headers: List<String>,
        alignments: List<TableAlign>,
        rows: List<List<String>>,
        old: Segment.Table,
    ): Segment.Table {
        val raw = MarkdownCodec.serializeTable(headers, alignments, rows)
        return Segment.Table(old.start, old.start + raw.length, headers, alignments, rows, raw)
    }
}
