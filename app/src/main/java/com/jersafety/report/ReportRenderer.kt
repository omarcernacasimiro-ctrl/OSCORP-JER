package com.jersafety.report

import android.content.Context
import android.graphics.*
import android.graphics.pdf.PdfDocument
import java.io.File
import java.io.FileOutputStream

object ReportRenderer {
    private const val W = 1280
    private const val H = 720

    private val NAVY = Color.parseColor("#0B3D7A")
    private val ORANGE = Color.parseColor("#F59E0B")
    private val DARK = Color.parseColor("#111827")
    private val LIGHT_BG = Color.parseColor("#F3F6FA")
    private val BORDER = Color.parseColor("#94A3B8")
    private val GREEN = Color.parseColor("#16A34A")
    private val YELLOW = Color.parseColor("#EAB308")
    private val RED = Color.parseColor("#DC2626")
    private val GRAY = Color.parseColor("#6B7280")

    fun generateFindingImage(context: Context, finding: Finding): File {
        val bmp = Bitmap.createBitmap(W, H, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        drawFindingSlide(canvas, finding)
        val safeType = if (finding.type == FindingType.ACTO) "Acto" else "Condicion"
        val outFile = File(context.cacheDir, "JER_${safeType}_${System.currentTimeMillis()}.png")
        FileOutputStream(outFile).use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
        bmp.recycle()
        return outFile
    }

    fun generatePdfFromProject(context: Context, p: ProjectData): File {
        val active = p.findings.filter { !it.archived }
        return buildPdf(context, p.name, p.semana, p.mes, p.anio, p.diasSinAccidentes, p.avisos, p.coverPhotoPath, p.crossDays, active, p)
    }

    fun generatePdfFromSnapshot(context: Context, p: ProjectData, snap: SavedWeeklyReport): File {
        return buildPdf(context, p.name, snap.semana, snap.mes, snap.anio, snap.diasSinAccidentes, snap.avisos, p.coverPhotoPath, snap.crossDays, snap.findings, p)
    }

    private fun buildPdf(
        context: Context, projectName: String, semana: Int, mes: String, anio: String,
        diasSinAcc: Int, avisos: String, coverPath: String?, crossDays: Map<Int, Int>,
        findings: List<Finding>, meta: ProjectData
    ): File {
        val doc = PdfDocument()
        var pageNum = 1
        val actos = findings.filter { it.type == FindingType.ACTO }
        val conds = findings.filter { it.type == FindingType.CONDICION }

        drawSlide(doc, pageNum++) { c -> drawCover(c, projectName, semana, anio, coverPath) }
        drawSlide(doc, pageNum++) { c -> drawDashboard(c, projectName, semana, mes, diasSinAcc, avisos, crossDays, actos, conds, meta) }
        drawSlide(doc, pageNum++) { c -> drawSectionDivider(c, "ACTOS INSEGUROS", "${actos.size} registros") }
        actos.forEach { f -> drawSlide(doc, pageNum++) { c -> drawFindingSlide(c, f) } }
        drawSlide(doc, pageNum++) { c -> drawSectionDivider(c, "CONDICIONES INSEGURAS", "${conds.size} registros") }
        conds.forEach { f -> drawSlide(doc, pageNum++) { c -> drawFindingSlide(c, f) } }
        drawSlide(doc, pageNum) { c -> drawClosing(c) }

        val cleanName = projectName.replace(Regex("[^A-Za-z0-9]"), "_").take(20)
        val outFile = File(context.cacheDir, "JER_${cleanName}_Sem${semana}.pdf")
        FileOutputStream(outFile).use { doc.writeTo(it) }
        doc.close()
        return outFile
    }

    private fun drawSlide(doc: PdfDocument, num: Int, block: (Canvas) -> Unit) {
        val pageInfo = PdfDocument.PageInfo.Builder(W, H, num).create()
        val page = doc.startPage(pageInfo)
        block(page.canvas)
        doc.finishPage(page)
    }

    private fun drawFindingSlide(c: Canvas, f: Finding) {
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        p.color = Color.WHITE
        c.drawRect(0f, 0f, W.toFloat(), H.toFloat(), p)

        p.color = DARK
        p.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        p.textSize = 20f
        p.textAlign = Paint.Align.LEFT
        val horaTxt = if (f.hora.isNotBlank()) "  (${f.hora})" else ""
        c.drawText("FECHA:  ${f.fecha}$horaTxt", 32f, 38f, p)

        p.textAlign = Paint.Align.RIGHT
        c.drawText("REPORTADO POR:  ${f.reportadoPor.uppercase()}", W - 32f, 38f, p)

        val leftX = 28f
        val colW = 602f
        val rightX = leftX + colW + 20f
        val topY = 54f

        // Columna Izquierda (Hallazgo)
        p.color = NAVY
        c.drawRect(leftX, topY, leftX + colW, topY + 46f, p)
        p.color = Color.WHITE
        p.textSize = 20f
        p.textAlign = Paint.Align.LEFT
        c.drawText("▲  ${f.type.label}", leftX + 18f, topY + 30f, p)

        drawPhotoRect(c, f.fotoHallazgoPath, RectF(leftX, topY + 50f, leftX + colW, topY + 382f))

        var ly = topY + 390f
        val lblW = 175f
        val valW = colW - lblW
        val rowH = if (f.type == FindingType.ACTO) 42f else 54f
        ly = drawNavyRow(c, leftX, ly, lblW, valW, if (f.type == FindingType.ACTO) 64f else 82f, "Situación", f.situacion.ifBlank { "Sin descripción" }, 4)
        ly = drawNavyRow(c, leftX, ly, lblW, valW, rowH, "Área", f.area, 1)
        if (f.type == FindingType.ACTO) {
            ly = drawNavyRow(c, leftX, ly, lblW, valW, rowH, "Personal invol.", f.personalInvolucrado.ifBlank { "N/A" }, 1)
        }
        drawNavyRow(c, leftX, ly, lblW, valW, rowH, "Responsable de obra", f.responsableObra, 1)

        // Columna Derecha (Corrección)
        p.color = ORANGE
        c.drawRect(rightX, topY, rightX + colW, topY + 46f, p)
        p.color = Color.WHITE
        p.textSize = 20f
        p.textAlign = Paint.Align.LEFT
        c.drawText("✓  CORRECCIÓN / ACCIÓN DE MEJORA", rightX + 18f, topY + 30f, p)

        drawPhotoRect(c, f.fotoCorreccionPath, RectF(rightX, topY + 50f, rightX + colW, topY + 382f))

        var ry = topY + 390f
        ry = drawNavyRow(c, rightX, ry, lblW, valW, 126f, "Acción de mejora\nrealizada", f.accionMejora.ifBlank { "PENDIENTE" }, 5)
        val corrDateTxt = if (f.horaCorreccion.isNotBlank() && f.fechaCorreccion != "PENDIENTE") {
            "${f.fechaCorreccion} (${f.horaCorreccion})"
        } else f.fechaCorreccion
        drawNavyRow(c, rightX, ry, lblW, valW, 64f, "Fecha corrección", corrDateTxt, 1)

        // Barra inferior de ESTATUS
        val barTop = 648f
        val barRect = RectF(28f, barTop, W - 28f, 704f)
        p.color = Color.WHITE
        c.drawRoundRect(barRect, 28f, 28f, p)
        p.style = Paint.Style.STROKE
        p.color = NAVY
        p.strokeWidth = 2.5f
        c.drawRoundRect(barRect, 28f, 28f, p)
        p.style = Paint.Style.FILL

        p.color = NAVY
        p.textSize = 18f
        p.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        p.textAlign = Paint.Align.LEFT
        c.drawText("ESTATUS", 56f, barTop + 35f, p)

        val statuses = listOf(FindingStatus.CERRADO, FindingStatus.EN_PROCESO, FindingStatus.PENDIENTE, FindingStatus.EXPIRADO)
        val startX = 240f
        val stepX = 250f
        statuses.forEachIndexed { idx, st ->
            val cx = startX + idx * stepX
            val cy = barTop + 28f
            val isSelected = f.status == st

            p.color = st.colorHex.toInt()
            c.drawCircle(cx, cy, 18f, p)
            if (isSelected) {
                p.color = Color.WHITE
                p.textSize = 22f
                p.textAlign = Paint.Align.CENTER
                c.drawText("✓", cx, cy + 8f, p)
            }

            p.color = if (isSelected) DARK else GRAY
            p.textSize = 16f
            p.typeface = Typeface.create(Typeface.DEFAULT, if (isSelected) Typeface.BOLD else Typeface.NORMAL)
            p.textAlign = Paint.Align.LEFT
            c.drawText(st.label, cx + 26f, cy + 6f, p)
        }
    }

    private fun drawNavyRow(
        c: Canvas, x: Float, y: Float, labelW: Float, valW: Float, rowH: Float,
        label: String, value: String, maxLines: Int
    ): Float {
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        p.color = NAVY
        c.drawRect(x, y, x + labelW, y + rowH, p)
        p.color = Color.WHITE
        c.drawRect(x + labelW, y, x + labelW + valW, y + rowH, p)
        p.style = Paint.Style.STROKE
        p.color = BORDER
        p.strokeWidth = 1.2f
        c.drawRect(x, y, x + labelW, y + rowH, p)
        c.drawRect(x + labelW, y, x + labelW + valW, y + rowH, p)
        p.style = Paint.Style.FILL

        p.color = Color.WHITE
        p.textSize = 14f
        p.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        p.textAlign = Paint.Align.LEFT
        label.split("\n").forEachIndexed { i, l ->
            c.drawText(l, x + 10f, y + 26f + i * 18f, p)
        }

        p.color = DARK
        p.textSize = 15f
        p.typeface = Typeface.DEFAULT
        drawWrappedText(c, value, x + labelW + 10f, y + 25f, valW - 18f, p, maxLines)
        return y + rowH
    }

    private fun drawPhotoRect(c: Canvas, path: String?, rect: RectF) {
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        if (!path.isNullOrBlank() && File(path).exists()) {
            drawBitmapCenterCrop(c, path, rect)
        } else {
            p.color = LIGHT_BG
            c.drawRect(rect, p)
            p.color = GRAY
            p.textSize = 18f
            p.textAlign = Paint.Align.CENTER
            c.drawText("Sin fotografía adjunta", rect.centerX(), rect.centerY(), p)
        }
        p.style = Paint.Style.STROKE
        p.color = BORDER
        p.strokeWidth = 1.5f
        c.drawRect(rect, p)
    }

    private fun drawLogoBadge(c: Canvas, x: Float, y: Float, w: Float, h: Float) {
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        p.color = NAVY
        c.drawRect(x, y, x + w * 0.48f, y + h, p)
        p.color = ORANGE
        c.drawRect(x + w * 0.50f, y, x + w, y + h, p)
        p.color = Color.WHITE
        p.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        p.textSize = h * 0.52f
        p.textAlign = Paint.Align.CENTER
        c.drawText("JER", x + w * 0.24f, y + h * 0.68f, p)
        p.textSize = h * 0.26f
        c.drawText("Safety", x + w * 0.75f, y + h * 0.44f, p)
        c.drawText("First", x + w * 0.75f, y + h * 0.76f, p)
    }

    private fun drawCover(c: Canvas, project: String, semana: Int, anio: String, coverPath: String?) {
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        p.color = NAVY
        c.drawRect(0f, 0f, W.toFloat(), H.toFloat(), p)
        coverPath?.let { drawBitmapCenterCrop(c, it, RectF(560f, 40f, 1240f, 680f)) } ?: run {
            p.color = Color.parseColor("#164E94")
            c.drawRoundRect(RectF(560f, 40f, 1240f, 680f), 16f, 16f, p)
            p.color = Color.WHITE
            p.textSize = 24f
            p.textAlign = Paint.Align.CENTER
            c.drawText("FOTO DE EQUIPO / PORTADA", 900f, 370f, p)
        }
        p.color = ORANGE
        c.drawRect(0f, 0f, 22f, H.toFloat(), p)
        drawLogoBadge(c, 55f, 45f, 220f, 95f)
        p.color = Color.WHITE
        p.textAlign = Paint.Align.LEFT
        p.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        p.textSize = 36f
        drawWrappedText(c, "REPORTE DE SEGUIMIENTO DE ACTOS Y CONDICIONES INSEGURAS", 55f, 220f, 470f, p, 4)
        p.color = ORANGE
        p.textSize = 24f
        drawWrappedText(c, project, 55f, 420f, 470f, p, 2)
        p.color = Color.WHITE
        p.textSize = 20f
        p.typeface = Typeface.DEFAULT
        c.drawText("HIGIENE, SEGURIDAD Y MEDIO AMBIENTE", 55f, 520f, p)
        p.color = ORANGE
        c.drawRoundRect(RectF(55f, 565f, 360f, 635f), 12f, 12f, p)
        p.color = NAVY
        p.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        p.textSize = 26f
        c.drawText("SEMANA $semana  |  $anio", 78f, 610f, p)
    }

    private fun drawDashboard(
        c: Canvas, project: String, semana: Int, mes: String, diasSinAcc: Int, avisos: String,
        crossDays: Map<Int, Int>, actos: List<Finding>, conds: List<Finding>, meta: ProjectData
    ) {
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        p.color = LIGHT_BG
        c.drawRect(0f, 0f, W.toFloat(), H.toFloat(), p)
        p.color = NAVY
        c.drawRect(0f, 0f, W.toFloat(), 82f, p)
        p.color = ORANGE
        c.drawRect(0f, 82f, W.toFloat(), 88f, p)
        p.color = Color.WHITE
        p.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        p.textSize = 26f
        p.textAlign = Paint.Align.LEFT
        c.drawText("TABLERO DE CONTROL DE SEGURIDAD", 30f, 42f, p)
        p.textSize = 16f
        p.typeface = Typeface.DEFAULT
        c.drawText("Proyecto: $project   |   Mes: $mes   |   Semana: $semana", 30f, 68f, p)
        drawLogoBadge(c, 1110f, 12f, 145f, 58f)

        p.color = Color.WHITE
        c.drawRoundRect(RectF(25f, 108f, 435f, 560f), 12f, 12f, p)
        p.color = NAVY
        p.textSize = 18f
        p.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        p.textAlign = Paint.Align.CENTER
        c.drawText("CRUZ DE SEGURIDAD", 230f, 138f, p)
        val cell = 38f; val gap = 4f; val originX = 46f; val originY = 175f
        val layout = listOf(
            Triple(1,3,0),Triple(2,4,0),Triple(3,5,0),Triple(4,3,1),Triple(5,4,1),Triple(6,5,1),
            Triple(7,0,2),Triple(8,1,2),Triple(9,2,2),Triple(10,3,2),Triple(11,4,2),Triple(12,5,2),Triple(13,6,2),Triple(14,7,2),Triple(15,8,2),
            Triple(16,0,3),Triple(17,1,3),Triple(18,2,3),Triple(19,3,3),Triple(20,4,3),Triple(21,5,3),Triple(22,6,3),Triple(23,7,3),Triple(24,8,3),
            Triple(25,3,4),Triple(26,4,4),Triple(27,5,4),Triple(28,3,5),Triple(29,4,5),Triple(30,5,5),Triple(31,7,5)
        )
        layout.forEach { (day, col, row) ->
            val left = originX + col * (cell + gap); val top = originY + row * (cell + gap)
            val status = crossDays[day] ?: 0
            p.color = when (status) { 1 -> GREEN; 2 -> YELLOW; 3 -> RED; else -> Color.parseColor("#E5E7EB") }
            c.drawRoundRect(RectF(left, top, left + cell, top + cell), 6f, 6f, p)
            p.color = if (status == 0) DARK else Color.WHITE
            p.textSize = 14f; p.textAlign = Paint.Align.CENTER
            c.drawText(day.toString(), left + cell / 2f, top + cell * 0.66f, p)
        }
        p.color = NAVY
        c.drawRoundRect(RectF(55f, 455f, 405f, 540f), 10f, 10f, p)
        p.color = ORANGE; p.textSize = 40f; p.textAlign = Paint.Align.CENTER
        c.drawText(diasSinAcc.toString(), 125f, 512f, p)
        p.color = Color.WHITE; p.textSize = 18f; p.textAlign = Paint.Align.LEFT
        c.drawText("DÍAS SIN ACCIDENTES", 180f, 495f, p)
        p.textSize = 12f; c.drawText("TU SEGURIDAD ES PRIMERO", 180f, 520f, p)

        p.color = Color.WHITE; c.drawRoundRect(RectF(455f, 108f, 875f, 560f), 12f, 12f, p)
        p.color = NAVY; c.drawRoundRect(RectF(455f, 108f, 875f, 148f), 12f, 12f, p)
        p.color = Color.WHITE; p.textSize = 15f; p.textAlign = Paint.Align.LEFT
        c.drawText("INDICADOR", 470f, 134f, p)
        p.textAlign = Paint.Align.CENTER; c.drawText("SEMANAL", 720f, 134f, p); c.drawText("ACUM.", 820f, 134f, p)
        val rows = listOf(
            Triple("Condiciones Inseguras", conds.size.toString(), (meta.acumCondicionesPrevias + conds.size).toString()),
            Triple("Actos Inseguros", actos.size.toString(), (meta.acumActosPrevios + actos.size).toString()),
            Triple("Incidentes", meta.incidentesSem.toString(), (meta.incidentesAcum + meta.incidentesSem).toString()),
            Triple("Accidentes Incapacitantes", meta.accidentesSem.toString(), (meta.accidentesAcum + meta.accidentesSem).toString()),
            Triple("Fatalidades", meta.fatalidadesSem.toString(), (meta.fatalidadesAcum + meta.fatalidadesSem).toString()),
            Triple("% Control de Admisión", meta.pctAdmision, meta.pctAdmision),
            Triple("% Pláticas 5 Minutos", meta.pctPlaticas, meta.pctPlaticas),
            Triple("% MTS", meta.pctMts, meta.pctMts)
        )
        rows.forEachIndexed { i, (label, sem, acum) ->
            val y = 185f + i * 44f
            if (i % 2 == 1) { p.color = LIGHT_BG; c.drawRect(460f, y - 26f, 870f, y + 14f, p) }
            p.color = DARK; p.textSize = 15f; p.typeface = Typeface.DEFAULT; p.textAlign = Paint.Align.LEFT
            c.drawText(label, 470f, y, p)
            p.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD); p.textAlign = Paint.Align.CENTER
            c.drawText(sem, 720f, y, p); c.drawText(acum, 820f, y, p)
        }

        drawSummaryCard(c, 895f, 108f, 360f, 216f, "CONDICIONES INSEGURAS", conds)
        drawSummaryCard(c, 895f, 344f, 360f, 216f, "ACTOS INSEGUROS", actos)

        p.color = Color.WHITE; c.drawRoundRect(RectF(25f, 578f, 1255f, 695f), 12f, 12f, p)
        p.color = ORANGE; c.drawRect(25f, 578f, 37f, 695f, p)
        p.color = NAVY; p.textSize = 16f; p.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD); p.textAlign = Paint.Align.LEFT
        c.drawText("AVISOS DE LA SEMANA:", 55f, 606f, p)
        p.color = DARK; p.typeface = Typeface.DEFAULT; p.textSize = 15f
        drawWrappedText(c, avisos.ifBlank { "Sin avisos adicionales." }, 55f, 632f, 1180f, p, 3)
    }

    private fun drawSummaryCard(c: Canvas, x: Float, y: Float, w: Float, h: Float, title: String, list: List<Finding>) {
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        p.color = Color.WHITE; c.drawRoundRect(RectF(x, y, x + w, y + h), 12f, 12f, p)
        p.color = NAVY; c.drawRoundRect(RectF(x, y, x + w, y + 40f), 12f, 12f, p)
        p.color = Color.WHITE; p.textSize = 15f; p.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD); p.textAlign = Paint.Align.CENTER
        c.drawText(title, x + w / 2f, y + 26f, p)
        val closed = list.count { it.status == FindingStatus.CERRADO }
        val pending = list.count { it.status == FindingStatus.PENDIENTE || it.status == FindingStatus.EN_PROCESO }
        val expired = list.count { it.status == FindingStatus.EXPIRADO }
        val pct = if (list.isEmpty()) 100 else (closed * 100) / list.size
        val stats = listOf(
            Triple("Corregidos", closed.toString(), GREEN),
            Triple("Pendientes", pending.toString(), RED),
            Triple("Expirados", expired.toString(), Color.parseColor("#7C3AED")),
            Triple("Cumplimiento", "$pct%", NAVY)
        )
        stats.forEachIndexed { idx, (lbl, valStr, col) ->
            val colX = x + 18f + (idx % 2) * (w / 2f - 10f)
            val rowY = y + 58f + (idx / 2) * 74f
            p.color = LIGHT_BG; c.drawRoundRect(RectF(colX, rowY, colX + w / 2f - 26f, rowY + 62f), 8f, 8f, p)
            p.color = col; p.textSize = 24f; p.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD); p.textAlign = Paint.Align.CENTER
            c.drawText(valStr, colX + (w / 2f - 26f) / 2f, rowY + 34f, p)
            p.color = DARK; p.textSize = 12f; p.typeface = Typeface.DEFAULT
            c.drawText(lbl, colX + (w / 2f - 26f) / 2f, rowY + 52f, p)
        }
    }

    private fun drawSectionDivider(c: Canvas, title: String, subtitle: String) {
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        p.color = NAVY; c.drawRect(0f, 0f, W.toFloat(), H.toFloat(), p)
        p.color = ORANGE; c.drawRect(0f, H / 2f - 70f, 36f, H / 2f + 70f, p)
        drawLogoBadge(c, 1080f, 30f, 165f, 70f)
        p.color = Color.WHITE; p.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD); p.textSize = 54f; p.textAlign = Paint.Align.LEFT
        c.drawText(title, 85f, H / 2f + 10f, p)
        p.color = ORANGE; p.textSize = 24f
        c.drawText(subtitle.uppercase(), 85f, H / 2f + 55f, p)
    }

    private fun drawClosing(c: Canvas) {
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        p.color = NAVY; c.drawRect(0f, 0f, W.toFloat(), H.toFloat(), p)
        drawLogoBadge(c, W / 2f - 180f, 160f, 360f, 160f)
        p.color = Color.WHITE; p.textSize = 24f; p.typeface = Typeface.create(Typeface.DEFAULT, Typeface.ITALIC); p.textAlign = Paint.Align.CENTER
        c.drawText("Proverbios 27:12:", W / 2f, 430f, p)
        p.color = ORANGE; p.textSize = 22f
        c.drawText("\"El prudente ve el peligro y lo evita; el inexperto sigue adelante y sufre las consecuencias.\"", W / 2f, 475f, p)
    }

    private fun drawBitmapCenterCrop(c: Canvas, path: String, dest: RectF) {
        val bmp = BitmapFactory.decodeFile(path) ?: return
        val srcRatio = bmp.width.toFloat() / bmp.height
        val dstRatio = dest.width() / dest.height()
        val srcRect = if (srcRatio > dstRatio) {
            val newW = (bmp.height * dstRatio).toInt()
            val left = (bmp.width - newW) / 2
            Rect(left, 0, left + newW, bmp.height)
        } else {
            val newH = (bmp.width / dstRatio).toInt()
            val top = (bmp.height - newH) / 2
            Rect(0, top, bmp.width, top + newH)
        }
        c.drawBitmap(bmp, srcRect, dest, Paint(Paint.FILTER_BITMAP_FLAG))
        bmp.recycle()
    }

    private fun drawWrappedText(c: Canvas, text: String, x: Float, startY: Float, maxW: Float, p: Paint, maxLines: Int): Float {
        val words = text.replace("\n", " ").split(" ")
        var line = ""
        var y = startY
        var lines = 0
        val lineHeight = p.textSize * 1.30f
        for (word in words) {
            val test = if (line.isEmpty()) word else "$line $word"
            if (p.measureText(test) <= maxW) {
                line = test
            } else {
                c.drawText(line, x, y, p)
                y += lineHeight
                lines++
                if (lines >= maxLines) return y
                line = word
            }
        }
        if (line.isNotEmpty() && lines < maxLines) {
            c.drawText(line, x, y, p)
            y += lineHeight
        }
        return y
    }
}
