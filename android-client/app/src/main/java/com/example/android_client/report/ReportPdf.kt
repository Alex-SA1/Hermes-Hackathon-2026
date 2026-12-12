package com.example.android_client.report

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import android.text.StaticLayout
import android.text.TextPaint
import java.io.File

/** A finished PDF. [pageTexts] is the same content for screen readers, because the preview shows pictures of pages. */
data class ReportFile(val file: File, val pageTexts: List<String>)

// A4, in points.
private const val PAGE_WIDTH = 595
private const val PAGE_HEIGHT = 842
private const val MARGIN = 48f
private const val TEXT_WIDTH = PAGE_WIDTH - 2 * MARGIN
private const val BOTTOM = PAGE_HEIGHT - 72f
private const val BAR_START = MARGIN + 150f
private const val BAR_MAX_WIDTH = TEXT_WIDTH - 190f
private const val BAR_HEIGHT = 10f
private const val BAR_ROW = 18f

private const val BROWN = 0xFF241A14.toInt()
private const val SOFT_BROWN = 0xFF59463C.toInt()
private const val ORANGE = 0xFFA04100.toInt()

private fun paint(size: Float, color: Int, bold: Boolean = false) = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
    textSize = size
    this.color = color
    typeface = Typeface.create(Typeface.SANS_SERIF, if (bold) Typeface.BOLD else Typeface.NORMAL)
}

private class Page {
    val drawings = mutableListOf<(Canvas) -> Unit>()
    val text = StringBuilder()
}

/** Places every line first and draws after, because the footer needs to know how many pages there are. */
private class Layout {
    val pages = mutableListOf(Page())
    private var y = MARGIN

    fun text(text: String, paint: TextPaint, spaceBefore: Float, keepWithNext: Float = 0f) {
        val lines = StaticLayout.Builder.obtain(text, 0, text.length, paint, TEXT_WIDTH.toInt()).build()
        y += spaceBefore
        repeat(lines.lineCount) { i ->
            val height = (lines.getLineBottom(i) - lines.getLineTop(i)).toFloat()
            makeRoom(height + keepWithNext)
            val baseline = y + lines.getLineBaseline(i) - lines.getLineTop(i)
            val line = text.substring(lines.getLineStart(i), lines.getLineEnd(i)).trimEnd()
            pages.last().drawings += { it.drawText(line, MARGIN, baseline, paint) }
            pages.last().text.appendLine(line)
            y += height
        }
    }

    fun bar(bar: ReportLine.Bar, text: TextPaint, fill: Paint) {
        makeRoom(BAR_ROW)
        val top = y
        val width = if (bar.longest == 0) 0f else BAR_MAX_WIDTH * bar.count / bar.longest
        pages.last().drawings += { canvas ->
            canvas.drawText(bar.label, MARGIN, top + BAR_HEIGHT, text)
            if (width > 0) canvas.drawRoundRect(BAR_START, top, BAR_START + width, top + BAR_HEIGHT, 4f, 4f, fill)
            canvas.drawText(bar.count.toString(), BAR_START + width + 8f, top + BAR_HEIGHT, text)
        }
        pages.last().text.appendLine("${bar.label}: ${bar.count}")
        y += BAR_ROW
    }

    private fun makeRoom(height: Float) {
        if (y + height <= BOTTOM) return
        pages += Page()
        y = MARGIN
    }
}

fun writeReportPdf(lines: List<ReportLine>, file: File): ReportFile {
    val title = paint(24f, ORANGE, bold = true)
    val heading = paint(15f, BROWN, bold = true)
    val body = paint(11f, BROWN)
    val note = paint(10f, SOFT_BROWN)
    val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = ORANGE }

    val layout = Layout()
    lines.forEach { line ->
        when (line) {
            is ReportLine.Title -> layout.text(line.text, title, spaceBefore = 0f)
            // A heading never stays alone at the bottom of a page.
            is ReportLine.Heading -> layout.text(line.text, heading, spaceBefore = 20f, keepWithNext = 48f)
            is ReportLine.Body -> layout.text(line.text, body, spaceBefore = 6f)
            is ReportLine.Note -> layout.text(line.text, note, spaceBefore = 2f)
            is ReportLine.Bar -> layout.bar(line, note, fill)
        }
    }

    val document = PdfDocument()
    try {
        layout.pages.forEachIndexed { index, content ->
            val page = document.startPage(PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, index + 1).create())
            content.drawings.forEach { it(page.canvas) }
            page.canvas.drawText("Page ${index + 1} of ${layout.pages.size} · Made on the phone. Private notes are never included.",
                MARGIN, PAGE_HEIGHT - 36f, note)
            document.finishPage(page)
        }
        file.parentFile?.mkdirs()
        file.outputStream().use(document::writeTo)
    } finally {
        document.close()
    }
    return ReportFile(file, layout.pages.map { it.text.toString() })
}

/** A picture of one page of the real file, so the preview can't differ from what gets shared. */
fun renderPage(file: File, index: Int, width: Int): Bitmap =
    ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY).use { descriptor ->
        PdfRenderer(descriptor).use { renderer ->
            renderer.openPage(index).use { page ->
                Bitmap.createBitmap(width, width * page.height / page.width, Bitmap.Config.ARGB_8888).also {
                    it.eraseColor(Color.WHITE)
                    page.render(it, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                }
            }
        }
    }
