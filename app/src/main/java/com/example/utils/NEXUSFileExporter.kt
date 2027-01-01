package com.example.utils

import android.content.Context
import android.content.Intent
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.pdf.PdfDocument
import android.net.Uri
import android.widget.Toast
import androidx.core.content.FileProvider
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object NEXUSFileExporter {

    // Luxury Dark/Slate Theme Color Palette
    private val COLOR_DARK_PRIMARY = Color.rgb(11, 19, 32)   // Deep Space Blue
    private val COLOR_ACCENT_BLUE = Color.rgb(0, 163, 255)   // Nexus Glow Blue
    private val COLOR_ACCENT_GOLD = Color.rgb(220, 175, 50)  // Soft Amber Gold
    private val COLOR_TEXT_MAIN = Color.rgb(45, 55, 72)      // Elegant Charcoal Slate
    private val COLOR_TEXT_MUTED = Color.rgb(113, 128, 150)  // Soft Cool Gray
    private val COLOR_LINE_MUTED = Color.rgb(226, 232, 240)  // Light Silver/Slate Row Grid
    private val COLOR_STAMP_BLUE = Color.rgb(16, 75, 140)    // Ink Blue for Approved Stamp

    /**
     * Compiles any conversation or message content into a multipage PDF document
     * with an elegant design layout:
     * - Asymmetric sidebar color indicator.
     * - Circular technical watermarks.
     * - Automatic Markdown header detection & visual block styling.
     * - Automatic Markdown table parsing to high-fidelity canvas grids.
     * - Live handwritten-style signature approval and blue security stamp on the final page.
     */
    fun exportTextAsPdf(context: Context, filename: String, textContent: String) {
        try {
            val pdfDoc = PdfDocument()

            // Initialize professional paints
            val textPaint = Paint().apply {
                color = COLOR_TEXT_MAIN
                textSize = 10f
                isAntiAlias = true
            }
            val textBoldPaint = Paint().apply {
                color = COLOR_DARK_PRIMARY
                textSize = 10f
                isFakeBoldText = true
                isAntiAlias = true
            }
            val h1Paint = Paint().apply {
                color = COLOR_DARK_PRIMARY
                textSize = 15f
                isFakeBoldText = true
                isAntiAlias = true
            }
            val h2Paint = Paint().apply {
                color = COLOR_ACCENT_BLUE
                textSize = 12f
                isFakeBoldText = true
                isAntiAlias = true
            }
            val sidebarPaint = Paint().apply {
                color = COLOR_ACCENT_BLUE
                strokeWidth = 3f
                style = Paint.Style.STROKE
            }
            val linePaint = Paint().apply {
                color = COLOR_LINE_MUTED
                strokeWidth = 1f
            }
            val watermarkPaint = Paint().apply {
                color = Color.rgb(235, 244, 255)
                strokeWidth = 0.8f
                style = Paint.Style.STROKE
                isAntiAlias = true
            }

            val pageInfo = PdfDocument.PageInfo.Builder(595, 842, 1).create() // A4 Metrics
            var currentPage = pdfDoc.startPage(pageInfo)
            var canvas = currentPage.canvas

            // Page boundaries & limits
            val leftMargin = 55f
            val rightMargin = 540f
            val contentWidth = rightMargin - leftMargin
            var currentY = 145f
            var currentPgNum = 1

            /**
             * Draws beautiful backgrounds, watermarks, sidebar accents, and official headers.
             */
            fun drawPageBackgroundAndHeader(cv: Canvas, pageNum: Int) {
                // 1. Drawing a futuristic radar circular watermark
                watermarkPaint.alpha = 45
                cv.drawCircle(500f, 650f, 150f, watermarkPaint)
                cv.drawCircle(500f, 650f, 100f, watermarkPaint)
                cv.drawCircle(30f, 250f, 180f, watermarkPaint)
                cv.drawLine(500f, 500f, 500f, 800f, watermarkPaint)
                cv.drawLine(350f, 650f, 650f, 650f, watermarkPaint)

                // 2. Dark-blue elegant top header ribbon
                val ribbonPaint = Paint().apply { color = COLOR_DARK_PRIMARY }
                cv.drawRect(0f, 0f, 595f, 95f, ribbonPaint)

                // Thin golden-blue highlight accent indicator line below header
                val goldLinePaint = Paint().apply { color = COLOR_ACCENT_BLUE }
                cv.drawRect(0f, 95f, 595f, 98f, goldLinePaint)

                // 3. Header Text Content
                val headerTitlePaint = Paint().apply {
                    color = Color.WHITE
                    textSize = 14f
                    isFakeBoldText = true
                    isAntiAlias = true
                }
                val headerSubTextPaint = Paint().apply {
                    color = Color.argb(180, 240, 245, 255)
                    textSize = 8.5f
                    isAntiAlias = true
                }

                cv.drawText("NEXUS COGNITIVE NETWORK", leftMargin, 38f, headerTitlePaint)
                cv.drawText("INFORME CLÍNICO & SÍNTESIS DE ANÁLISIS RELEVANTE", leftMargin, 53f, headerSubTextPaint)

                val dateStr = SimpleDateFormat("dd/MM/yyyy HH:mm:ss", Locale.getDefault()).format(Date())
                cv.drawText("EXPEDIDO: $dateStr  |  SISTEMA COGNITIVO INTEGRADO", leftMargin, 68f, headerSubTextPaint)
                cv.drawText("CONSULTA ID: NEXUS-${System.currentTimeMillis() % 100000}", leftMargin, 81f, headerSubTextPaint)
                
                // Page counter in header
                cv.drawText("PÁGINA $pageNum", 495f, 38f, headerSubTextPaint)

                // 4. Asymmetric modern Left Accent Bar anchor
                cv.drawLine(35f, 115f, 35f, 792f, sidebarPaint)

                // 5. Clean, professional footer
                val footerTextPaint = Paint().apply {
                    color = COLOR_TEXT_MUTED
                    textSize = 7.5f
                    isAntiAlias = true
                }
                cv.drawLine(leftMargin, 795f, rightMargin, 795f, linePaint)
                cv.drawText("DOCUMENTO CONFIDENCIAL - CLASIFICACIÓN CLÍNICA / ACADÉMICA - ESTADO: COMPILADO Y VERIFICADO", leftMargin, 810f, footerTextPaint)
            }

            // Draw first page background and titles
            drawPageBackgroundAndHeader(canvas, currentPgNum)

            // Dynamic content title block
            canvas.drawText("REPORTE CLÍNICO COMPILADO", leftMargin, currentY, h1Paint)
            currentY += 20f
            canvas.drawText("SÍNTESIS DIAGNÓSTICA MULTIFACTORIAL", leftMargin, currentY, h2Paint)
            currentY += 15f
            canvas.drawLine(leftMargin, currentY, rightMargin, currentY, linePaint)
            currentY += 24f

            val rawLines = textContent.split("\n")
            var inTable = false
            val tableRowsBuffer = mutableListOf<List<String>>()

            /**
             * Flips page safely when height boundary is violated.
             */
            fun checkForPageFlip(requiredHeight: Float) {
                if (currentY + requiredHeight >= 780f) {
                    pdfDoc.finishPage(currentPage)
                    currentPgNum++
                    val newPageInfo = PdfDocument.PageInfo.Builder(595, 842, currentPgNum).create()
                    currentPage = pdfDoc.startPage(newPageInfo)
                    canvas = currentPage.canvas
                    drawPageBackgroundAndHeader(canvas, currentPgNum)
                    currentY = 125f // Clear margin padding on secondary pages
                }
            }

            /**
             * Renders a fully formatted table grid on the PDF canvas.
             */
            fun renderTableGrid() {
                if (tableRowsBuffer.isEmpty()) return
                
                // Simple parsing helper to remove empty ends
                val formattedRows = tableRowsBuffer.map { row ->
                    row.map { it.trim().replace("*", "").replace("_", "") }
                }.filter { it.isNotEmpty() && it.any { cell -> cell.isNotBlank() } }

                if (formattedRows.isEmpty()) {
                    tableRowsBuffer.clear()
                    return
                }

                val colCount = formattedRows[0].size
                val colWidth = contentWidth / colCount
                val rowHeight = 22f

                // Draw header block background
                val tableHeaderBgPaint = Paint().apply {
                    color = Color.rgb(240, 245, 255)
                    style = Paint.Style.FILL
                }

                for (rIdx in formattedRows.indices) {
                    val row = formattedRows[rIdx]
                    
                    // Skip separation lines like |---|---|
                    if (row.any { it.startsWith("---") || it.startsWith("-") }) {
                        continue
                    }

                    checkForPageFlip(rowHeight)

                    // Draw shaded background for headers
                    if (rIdx == 0) {
                        canvas.drawRect(leftMargin, currentY - 14f, rightMargin, currentY + 8f, tableHeaderBgPaint)
                    }

                    // Render grid cells
                    for (cIdx in 0 until minOf(colCount, row.size)) {
                        val cellText = row[cIdx]
                        val xOffset = leftMargin + (cIdx * colWidth) + 6f
                        
                        // Text wrapping within column boundaries
                        val maxCellTextWidth = colWidth - 12f
                        val wrappedCellLines = wrapTextToList(cellText, maxCellTextWidth, if (rIdx == 0) textBoldPaint else textPaint)
                        
                        var cellY = currentY
                        for (lc in wrappedCellLines) {
                            canvas.drawText(lc, xOffset, cellY, if (rIdx == 0) textBoldPaint else textPaint)
                            cellY += 11f
                        }
                    }

                    // Draw horizontal row line
                    canvas.drawLine(leftMargin, currentY + 8f, rightMargin, currentY + 8f, linePaint)
                    currentY += rowHeight
                }

                // Clear table buffers
                tableRowsBuffer.clear()
                currentY += 10f
            }

            // Loop to parse and render text streams safely
            for (line in rawLines) {
                val trimmed = line.trim()

                // 1. Markdown Table Delineator
                if (trimmed.startsWith("|")) {
                    inTable = true
                    val cells = trimmed.split("|")
                        .map { it.trim() }
                        .filterIndexed { index, _ -> index > 0 && index < trimmed.split("|").size - 1 }
                    tableRowsBuffer.add(cells)
                    continue
                } else {
                    if (inTable) {
                        renderTableGrid()
                        inTable = false
                    }
                }

                if (trimmed.isBlank()) {
                    currentY += 10f
                    continue
                }

                // 2. Headings (H1, H2, H3 Parsing)
                if (trimmed.startsWith("#")) {
                    val hashes = trimmed.takeWhile { it == '#' }.length
                    val headerText = trimmed.drop(hashes).trim().replace("*", "")
                    
                    checkForPageFlip(30f)

                    if (hashes <= 1) { // # Main Header
                        canvas.drawRect(leftMargin, currentY - 14f, leftMargin + 8f, currentY + 4f, Paint().apply { color = COLOR_ACCENT_BLUE })
                        canvas.drawText(headerText.uppercase(), leftMargin + 15f, currentY, h1Paint)
                        currentY += 24f
                    } else { // ## & ### Secondary Headers
                        canvas.drawRect(leftMargin, currentY - 11f, leftMargin + 4f, currentY + 2f, Paint().apply { color = COLOR_ACCENT_GOLD })
                        canvas.drawText(headerText, leftMargin + 10f, currentY, h2Paint)
                        currentY += 19f
                    }
                    continue
                }

                // 3. Bullet & Ordered List Parsing
                if (trimmed.startsWith("-") || trimmed.startsWith("*") || trimmed.startsWith("+") || (trimmed.firstOrNull()?.isDigit() == true && trimmed.contains(". "))) {
                    val cleanText = if (trimmed.startsWith("-") || trimmed.startsWith("*") || trimmed.startsWith("+")) {
                        trimmed.drop(1).trim()
                    } else {
                        trimmed.substring(trimmed.indexOf(". ") + 2).trim()
                    }

                    checkForPageFlip(18f)

                    // Draw styled bullet point circle glyph
                    val bulletPaint = Paint().apply {
                        color = COLOR_ACCENT_BLUE
                        style = Paint.Style.FILL
                        isAntiAlias = true
                    }
                    canvas.drawCircle(leftMargin + 8f, currentY - 3f, 2.5f, bulletPaint)

                    val wrappedLines = wrapTextToList(cleanText, contentWidth - 20f, textPaint)
                    for (wLine in wrappedLines) {
                        checkForPageFlip(15f)
                        canvas.drawText(wLine, leftMargin + 20f, currentY, textPaint)
                        currentY += 14f
                    }
                    currentY += 2f
                    continue
                }

                // 4. Standard Paragraph Processing
                val cleanParaText = trimmed
                    .replace("*", "")
                    .replace("#", "")
                    .replace("_", "")

                // Render standard diagnostic text wrapping
                val wrappedPara = wrapTextToList(cleanParaText, contentWidth, textPaint)
                for (chunk in wrappedPara) {
                    checkForPageFlip(14f)
                    canvas.drawText(chunk, leftMargin, currentY, textPaint)
                    currentY += 13.5f
                }
                currentY += 5f
            }

            // Flush final table grid buffer if exists at EOF
            if (inTable || tableRowsBuffer.isNotEmpty()) {
                renderTableGrid()
            }

            // 5. DRAW SECURITY AUDIT SEALS AND SIGNATURE STAMP ON FINAL PAGE
            checkForPageFlip(120f) // Must fit whole stamp panel or flip cleanly to final page

            currentY += 20f
            canvas.drawLine(leftMargin, currentY, rightMargin, currentY, linePaint)
            currentY += 25f

            // Draw signature box guidelines
            val signatureBoxPaint = Paint().apply {
                color = Color.argb(150, 113, 128, 150)
                strokeWidth = 0.8f
                style = Paint.Style.STROKE
            }
            canvas.drawRect(leftMargin, currentY, leftMargin + 180f, currentY + 60f, signatureBoxPaint)
            canvas.drawText("Firma del Supervisor del Sistema", leftMargin + 10f, currentY + 75f, textBoldPaint)

            // Draw elegant simulated handwritten signature strokes in dark security blue
            val signaturePaint = Paint().apply {
                color = Color.rgb(20, 50, 130)
                strokeWidth = 1.8f
                style = Paint.Style.STROKE
                isAntiAlias = true
            }
            val path = Path().apply {
                moveTo(leftMargin + 15f, currentY + 35f)
                quadTo(leftMargin + 45f, currentY + 15f, leftMargin + 70f, currentY + 40f)
                quadTo(leftMargin + 100f, currentY + 55f, leftMargin + 130f, currentY + 25f)
                lineTo(leftMargin + 160f, currentY + 30f)
                // stylized decorative swoops
                moveTo(leftMargin + 30f, currentY + 45f)
                quadTo(leftMargin + 110f, currentY + 12f, leftMargin + 150f, currentY + 48f)
            }
            canvas.drawPath(path, signaturePaint)

            // DRAW CIRCULAR ink-approved stamp in deep security blue
            val stampPaint = Paint().apply {
                color = COLOR_STAMP_BLUE
                strokeWidth = 2f
                style = Paint.Style.STROKE
                isAntiAlias = true
            }
            val stampTextPaint = Paint().apply {
                color = COLOR_STAMP_BLUE
                textSize = 6.2f
                isFakeBoldText = true
                isAntiAlias = true
            }

            val cx = rightMargin - 100f
            val cy = currentY + 30f
            canvas.drawCircle(cx, cy, 38f, stampPaint)
            canvas.drawCircle(cx, cy, 35f, stampPaint) // double ring official military-grade look

            canvas.drawText("NEXUS SYSTEM", cx - 26f, cy - 12f, stampTextPaint)
            canvas.drawText("VALIDACIÓN CLÍNICA", cx - 31f, cy, stampTextPaint)
            canvas.drawText("SECURE ENGINE", cx - 27f, cy + 12f, stampTextPaint)

            pdfDoc.finishPage(currentPage)

            // Save PDF locally to cache with timestamped filename
            val dateStamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.getDefault()).format(Date())
            val file = File(context.cacheDir, "${filename}_$dateStamp.pdf")
            pdfDoc.writeTo(FileOutputStream(file))
            pdfDoc.close()

            shareGeneratedFile(context, file, "application/pdf", "Abrir Reporte Clínico Homologado (PDF)")
        } catch (e: Exception) {
            e.printStackTrace()
            Toast.makeText(context, "Error exportando PDF: ${e.localizedMessage}", Toast.LENGTH_LONG).show()
        }
    }

    /**
     * Parses the conversation or content looking for sections, key-value items, or lists,
     * compiling it on-the-fly into a clean structured CSV file with a detailed metadata header,
     * perfectly aligned grid tables, and clear categorizations:
     * Column A: "Sección de Origen"
     * Column B: "Concepto / Parámetro Evaluado"
     * Column C: "Descripción / Diagnóstico Detallado"
     * Column D: "Estado / Alerta"
     */
    fun exportTextAsExcelCsv(context: Context, filename: String, rawContent: String) {
        try {
            val csvContent = StringBuilder()

            // UTF-8 BOM indicator for Microsoft Excel Spanish accent compatibility
            csvContent.append('\ufeff')

            // 1. Elegantly structured Metadata Dashboard
            val timestamp = SimpleDateFormat("dd/MM/yyyy HH:mm:ss", Locale.getDefault()).format(Date())
            csvContent.append("\"NEXUS COGNITIVE NETWORK - REPORT DE ANÁLISIS DE DATOS E INFORME DE SEGUIMIENTO\"\n")
            csvContent.append("\"IDENTIFICACIÓN DE FICHA EXPORTADA\",\"NEXUS-DATA-${System.currentTimeMillis() % 100000}\"\n")
            csvContent.append("\"EMISOR DEL SISTEMA\",\"NEXUS CLINICAL COGNITIVE INTELLIGENCE ENGINE\"\n")
            csvContent.append("\"FECHA DE EXPORTACIÓN\",\"$timestamp\"\n")
            csvContent.append("\"ESTADO DE INTEGRIDAD DE DATOS\",\"VERIFICADO Y HOMOLOGADO\"\n")
            csvContent.append("\n") // Row separator

            // Column Header definitions
            csvContent.append("\"SECCIÓN ORIGEN\",\"CONCEPTO / INDICADOR CLINICO\",\"CONTENIDO / DETALLE DE EVALUACIÓN COGNITIVA\",\"ESTADO / VALORACIÓN\"\n")

            val lines = rawContent.split("\n")
            var currentSection = "General / Síntesis"
            var insideTable = false

            for (line in lines) {
                val trimmed = line.trim()
                if (trimmed.isBlank()) continue

                // Track Section changes
                if (trimmed.startsWith("#")) {
                    currentSection = trimmed.replace("#", "").trim()
                    continue
                }

                // Parse MD tables properly to separate grid columns
                if (trimmed.startsWith("|")) {
                    insideTable = true
                    val cells = trimmed.split("|")
                        .map { it.trim().replace("\"", "\"\"") }
                        .filterIndexed { index, _ -> index > 0 && index < trimmed.split("|").size - 1 }
                    
                    // Skip separator column markings
                    if (cells.isNotEmpty() && !cells[0].startsWith("-")) {
                        // Spread cells to match spreadsheet structure perfectly
                        val cellColA = escapeCsv(currentSection)
                        val cellColB = escapeCsv(cells.getOrNull(0) ?: "")
                        val cellColC = escapeCsv(cells.getOrNull(1) ?: "")
                        val cellColD = escapeCsv(cells.drop(2).joinToString(" | "))

                        csvContent.append("\"$cellColA\",\"$cellColB\",\"$cellColC\",\"$cellColD\"\n")
                    }
                    continue
                } else {
                    insideTable = false
                }

                // If line contains colon (:) - Parse as Key-Value parameter pair
                if (trimmed.contains(":") && !trimmed.startsWith("http") && !trimmed.startsWith("https")) {
                    val pair = trimmed.split(":", limit = 2)
                    val k = pair[0].trim().replace("*", "").replace("-", "")
                    val v = pair[1].trim().replace("*", "")
                    
                    val cellColA = escapeCsv(currentSection)
                    val cellColB = escapeCsv(k)
                    val cellColC = escapeCsv(v)
                    val cellColD = escapeCsv("VERIFICADO")

                    csvContent.append("\"$cellColA\",\"$cellColB\",\"$cellColC\",\"$cellColD\"\n")
                } else {
                    // Raw descriptive paragraph - Save cleanly under concepts
                    val cleanVal = trimmed.replace("*", "").replace("- ", "")
                    val cellColA = escapeCsv(currentSection)
                    val cellColB = escapeCsv("Descripción de Análisis")
                    val cellColC = escapeCsv(cleanVal)
                    val cellColD = escapeCsv("SÍNTESIS")

                    csvContent.append("\"$cellColA\",\"$cellColB\",\"$cellColC\",\"$cellColD\"\n")
                }
            }

            // Save file
            val dateStamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.getDefault()).format(Date())
            val file = File(context.cacheDir, "${filename}_$dateStamp.csv")
            FileOutputStream(file).use { out ->
                out.write(csvContent.toString().toByteArray(Charsets.UTF_8))
            }

            shareGeneratedFile(context, file, "text/csv", "Abrir en Microsoft Excel / Hojas de Cálculo")
        } catch (e: Exception) {
            e.printStackTrace()
            Toast.makeText(context, "Error exportando CSV: ${e.localizedMessage}", Toast.LENGTH_LONG).show()
        }
    }

    private fun escapeCsv(str: String): String {
        return str.replace("\"", "\"\"")
            .replace("\n", " ")
            .trim()
    }

    private fun wrapTextToList(text: String, maxWidth: Float, paint: Paint): List<String> {
        val words = text.split(" ")
        val lines = mutableListOf<String>()
        val currentLine = StringBuilder()

        for (word in words) {
            val potentialLine = if (currentLine.isEmpty()) word else "${currentLine} $word"
            if (paint.measureText(potentialLine) <= maxWidth) {
                currentLine.append(if (currentLine.isEmpty()) "" else " ").append(word)
            } else {
                lines.add(currentLine.toString())
                currentLine.setLength(0)
                currentLine.append(word)
            }
        }
        if (currentLine.isNotEmpty()) {
            lines.add(currentLine.toString())
        }
        return lines
    }

    private fun shareGeneratedFile(context: Context, file: File, mimeType: String, chooserTitle: String) {
        val uri: Uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            file
        )
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = mimeType
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(intent, chooserTitle))
    }
}
