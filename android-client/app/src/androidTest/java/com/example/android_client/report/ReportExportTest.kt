package com.example.android_client.report

import android.graphics.pdf.PdfRenderer
import androidx.core.content.FileProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.filters.SdkSuppress
import androidx.test.platform.app.InstrumentationRegistry
import com.example.android_client.demo.demoHistory
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.time.LocalDate
import java.time.ZoneOffset

@RunWith(AndroidJUnit4::class)
@SdkSuppress(minSdkVersion = 35)
class ReportExportTest {
    @Test
    fun exportedPdfIncludesSelectedPublicEntriesAndNoPrivateContent() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val today = LocalDate.of(2026, 12, 12)
        val history = demoHistory(today, ZoneOffset.UTC)
        val source = ReportSource(history.events, history.checkIns, history.journal, emptyMap())
        val selected = history.journal.single { it.body.startsWith("Played guitar") }
        val requested = history.journal.filter { it.isPrivate }.map { it.id }.toSet() + selected.id
        val report = buildReport(
            source, Period(today.minusDays(14), today), ReportSection.entries.toSet(), requested, ZoneOffset.UTC,
        )
        val file = File(context.cacheDir, "reports/export-test.pdf")
        try {
            val pdf = writeReportPdf(report.lines(), file)
            val uri = FileProvider.getUriForFile(context, "${context.packageName}.files", file)
            val descriptor = requireNotNull(context.contentResolver.openFileDescriptor(uri, "r"))
            val exportedText = PdfRenderer(descriptor).use { renderer ->
                (0 until renderer.pageCount).joinToString(" ") { index ->
                    renderer.openPage(index).use { page -> page.textContents.joinToString(" ") { it.text } }
                }
            }
            listOf(pdf.pageTexts.joinToString(" "), exportedText).forEach { text ->
                val normalized = text.replace(Regex("\\s+"), " ")
                assertTrue(normalized.contains("Played guitar for half an hour"))
                assertTrue(normalized.contains("Just bored"))
                assertFalse(normalized.contains("Movie night with friends"))
                assertFalse(normalized.contains("Avoiding an assignment"))
                assertFalse(normalized.contains("Could not stop checking the price"))
                assertFalse(normalized.contains("I keep opening Instagram"))
                assertFalse(normalized.contains("Checked prices at 2"))
            }
        } finally {
            file.delete()
        }
    }
}
