package com.jersafety.report

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.*

enum class FindingType(val label: String) {
    ACTO("ACTO INSEGURO"),
    CONDICION("CONDICIÓN INSEGURA")
}

enum class FindingStatus(val label: String, val colorHex: Long, val percent: Int) {
    CERRADO("CERRADO", 0xFF16A34A, 100),
    EN_PROCESO("EN PROCESO", 0xFFF59E0B, 50),
    PENDIENTE("PENDIENTE", 0xFFDC2626, 0),
    EXPIRADO("EXPIRADO", 0xFF7C3AED, 0)
}

data class Finding(
    val id: String = UUID.randomUUID().toString(),
    val type: FindingType = FindingType.CONDICION,
    val fecha: String = todayFormatted(),
    val hora: String = nowTimeFormatted(),
    val situacion: String = "",
    val area: String = "LALA CUB II NH3",
    val personalInvolucrado: String = "",
    val responsableObra: String = "ENRIQUE BUELNA",
    val accionMejora: String = "",
    val fechaCorreccion: String = "PENDIENTE",
    val horaCorreccion: String = "",
    val reportadoPor: String = "OMAR CERNA CASIMIRO",
    val status: FindingStatus = FindingStatus.PENDIENTE,
    val fotoHallazgoPath: String? = null,
    val fotoCorreccionPath: String? = null,
    val archived: Boolean = false,
    val weekCreated: Int = 1,
    val archivedWeek: Int? = null
)

data class SavedWeeklyReport(
    val id: String = UUID.randomUUID().toString(),
    val semana: Int,
    val mes: String,
    val anio: String,
    val savedAt: String,
    val diasSinAccidentes: Int,
    val avisos: String,
    val crossDays: Map<Int, Int>,
    val findings: List<Finding>
)

data class ProjectData(
    val id: String = UUID.randomUUID().toString(),
    val name: String = "585.01- LALA CUB II NH3",
    val anio: String = "2026",
    val mes: String = "DICIEMBRE",
    val semana: Int = 50,
    val diasSinAccidentes: Int = 13,
    val avisos: String = "",
    val coverPhotoPath: String? = null,
    val autoArchiveOnNewWeek: Boolean = true,
    val incidentesSem: Int = 0,
    val incidentesAcum: Int = 0,
    val accidentesSem: Int = 0,
    val accidentesAcum: Int = 0,
    val fatalidadesSem: Int = 0,
    val fatalidadesAcum: Int = 0,
    val pctAdmision: String = "100.00%",
    val pctPlaticas: String = "100.00%",
    val pctMts: String = "100.00%",
    val acumCondicionesPrevias: Int = 0,
    val acumActosPrevios: Int = 0,
    val crossDays: Map<Int, Int> = (1..31).associateWith { 0 },
    val findings: List<Finding> = emptyList(),
    val history: List<SavedWeeklyReport> = emptyList()
)

data class AppWorkspace(
    val activeProjectId: String,
    val projects: List<ProjectData>
) {
    val activeProject: ProjectData
        get() = projects.firstOrNull { it.id == activeProjectId } ?: projects.first()
}

fun todayFormatted(): String {
    val sdf = SimpleDateFormat("dd / MMM / yyyy", Locale("es", "MX"))
    return sdf.format(Date()).uppercase().replace(".", "")
}

fun nowTimeFormatted(): String {
    val sdf = SimpleDateFormat("HH:mm", Locale.getDefault())
    return sdf.format(Date())
}

fun formatDateFromPicker(year: Int, monthZeroBased: Int, day: Int): String {
    val cal = Calendar.getInstance().apply { set(year, monthZeroBased, day) }
    val sdf = SimpleDateFormat("dd / MMM / yyyy", Locale("es", "MX"))
    return sdf.format(cal.time).uppercase().replace(".", "")
}

class ReportRepository(private val context: Context) {
    private val prefs = context.getSharedPreferences("jer_safety_workspace_v2", Context.MODE_PRIVATE)

    fun loadWorkspace(): AppWorkspace {
        val raw = prefs.getString("workspace_json", null)
        if (raw == null) {
            val defaultProj = ProjectData()
            return AppWorkspace(defaultProj.id, listOf(defaultProj))
        }
        return try {
            val root = JSONObject(raw)
            val arr = root.optJSONArray("projects") ?: JSONArray()
            val list = mutableListOf<ProjectData>()
            for (i in 0 until arr.length()) {
                list.add(parseProject(arr.getJSONObject(i)))
            }
            if (list.isEmpty()) list.add(ProjectData())
            val activeId = root.optString("activeProjectId", list.first().id)
            AppWorkspace(activeId, list)
        } catch (_: Exception) {
            val defaultProj = ProjectData()
            AppWorkspace(defaultProj.id, listOf(defaultProj))
        }
    }

    fun saveWorkspace(ws: AppWorkspace) {
        val root = JSONObject().apply {
            put("activeProjectId", ws.activeProjectId)
            val arr = JSONArray()
            ws.projects.forEach { arr.put(serializeProject(it)) }
            put("projects", arr)
        }
        prefs.edit().putString("workspace_json", root.toString()).apply()
    }

    private fun serializeFinding(f: Finding) = JSONObject().apply {
        put("id", f.id)
        put("type", f.type.name)
        put("fecha", f.fecha)
        put("hora", f.hora)
        put("situacion", f.situacion)
        put("area", f.area)
        put("personalInvolucrado", f.personalInvolucrado)
        put("responsableObra", f.responsableObra)
        put("accionMejora", f.accionMejora)
        put("fechaCorreccion", f.fechaCorreccion)
        put("horaCorreccion", f.horaCorreccion)
        put("reportadoPor", f.reportadoPor)
        put("status", f.status.name)
        put("fotoHallazgoPath", f.fotoHallazgoPath ?: "")
        put("fotoCorreccionPath", f.fotoCorreccionPath ?: "")
        put("archived", f.archived)
        put("weekCreated", f.weekCreated)
        if (f.archivedWeek != null) put("archivedWeek", f.archivedWeek)
    }

    private fun parseFinding(f: JSONObject) = Finding(
        id = f.optString("id", UUID.randomUUID().toString()),
        type = runCatching { FindingType.valueOf(f.optString("type")) }.getOrDefault(FindingType.CONDICION),
        fecha = f.optString("fecha", todayFormatted()),
        hora = f.optString("hora", nowTimeFormatted()),
        situacion = f.optString("situacion", ""),
        area = f.optString("area", "LALA CUB II NH3"),
        personalInvolucrado = f.optString("personalInvolucrado", ""),
        responsableObra = f.optString("responsableObra", "ENRIQUE BUELNA"),
        accionMejora = f.optString("accionMejora", ""),
        fechaCorreccion = f.optString("fechaCorreccion", "PENDIENTE"),
        horaCorreccion = f.optString("horaCorreccion", ""),
        reportadoPor = f.optString("reportadoPor", "OMAR CERNA CASIMIRO"),
        status = runCatching { FindingStatus.valueOf(f.optString("status")) }.getOrDefault(FindingStatus.PENDIENTE),
        fotoHallazgoPath = f.optString("fotoHallazgoPath", "").ifBlank { null },
        fotoCorreccionPath = f.optString("fotoCorreccionPath", "").ifBlank { null },
        archived = f.optBoolean("archived", false),
        weekCreated = f.optInt("weekCreated", 1),
        archivedWeek = if (f.has("archivedWeek") && !f.isNull("archivedWeek")) f.optInt("archivedWeek") else null
    )

    private fun serializeProject(p: ProjectData) = JSONObject().apply {
        put("id", p.id)
        put("name", p.name)
        put("anio", p.anio)
        put("mes", p.mes)
        put("semana", p.semana)
        put("diasSinAccidentes", p.diasSinAccidentes)
        put("avisos", p.avisos)
        put("coverPhotoPath", p.coverPhotoPath ?: "")
        put("autoArchiveOnNewWeek", p.autoArchiveOnNewWeek)
        put("incidentesSem", p.incidentesSem)
        put("incidentesAcum", p.incidentesAcum)
        put("accidentesSem", p.accidentesSem)
        put("accidentesAcum", p.accidentesAcum)
        put("fatalidadesSem", p.fatalidadesSem)
        put("fatalidadesAcum", p.fatalidadesAcum)
        put("pctAdmision", p.pctAdmision)
        put("pctPlaticas", p.pctPlaticas)
        put("pctMts", p.pctMts)
        put("acumCondicionesPrevias", p.acumCondicionesPrevias)
        put("acumActosPrevios", p.acumActosPrevios)

        val crossObj = JSONObject()
        p.crossDays.forEach { (k, v) -> crossObj.put(k.toString(), v) }
        put("crossDays", crossObj)

        val fArr = JSONArray()
        p.findings.forEach { fArr.put(serializeFinding(it)) }
        put("findings", fArr)

        val hArr = JSONArray()
        p.history.forEach { h ->
            hArr.put(JSONObject().apply {
                put("id", h.id)
                put("semana", h.semana)
                put("mes", h.mes)
                put("anio", h.anio)
                put("savedAt", h.savedAt)
                put("diasSinAccidentes", h.diasSinAccidentes)
                put("avisos", h.avisos)
                val hc = JSONObject()
                h.crossDays.forEach { (k, v) -> hc.put(k.toString(), v) }
                put("crossDays", hc)
                val hf = JSONArray()
                h.findings.forEach { hf.put(serializeFinding(it)) }
                put("findings", hf)
            })
        }
        put("history", hArr)
    }

    private fun parseProject(j: JSONObject): ProjectData {
        val crossObj = j.optJSONObject("crossDays")
        val crossMap = (1..31).associateWith { day -> crossObj?.optInt(day.toString(), 0) ?: 0 }

        val fArr = j.optJSONArray("findings") ?: JSONArray()
        val fList = (0 until fArr.length()).map { parseFinding(fArr.getJSONObject(it)) }

        val hArr = j.optJSONArray("history") ?: JSONArray()
        val hList = (0 until hArr.length()).map { idx ->
            val h = hArr.getJSONObject(idx)
            val hcObj = h.optJSONObject("crossDays")
            val hcMap = (1..31).associateWith { d -> hcObj?.optInt(d.toString(), 0) ?: 0 }
            val hfArr = h.optJSONArray("findings") ?: JSONArray()
            val hfList = (0 until hfArr.length()).map { parseFinding(hfArr.getJSONObject(it)) }
            SavedWeeklyReport(
                id = h.optString("id", UUID.randomUUID().toString()),
                semana = h.optInt("semana", 1),
                mes = h.optString("mes", "DICIEMBRE"),
                anio = h.optString("anio", "2026"),
                savedAt = h.optString("savedAt", ""),
                diasSinAccidentes = h.optInt("diasSinAccidentes", 0),
                avisos = h.optString("avisos", ""),
                crossDays = hcMap,
                findings = hfList
            )
        }

        return ProjectData(
            id = j.optString("id", UUID.randomUUID().toString()),
            name = j.optString("name", "585.01- LALA CUB II NH3"),
            anio = j.optString("anio", "2026"),
            mes = j.optString("mes", "DICIEMBRE"),
            semana = j.optInt("semana", 50),
            diasSinAccidentes = j.optInt("diasSinAccidentes", 13),
            avisos = j.optString("avisos", ""),
            coverPhotoPath = j.optString("coverPhotoPath", "").ifBlank { null },
            autoArchiveOnNewWeek = j.optBoolean("autoArchiveOnNewWeek", true),
            incidentesSem = j.optInt("incidentesSem", 0),
            incidentesAcum = j.optInt("incidentesAcum", 0),
            accidentesSem = j.optInt("accidentesSem", 0),
            accidentesAcum = j.optInt("accidentesAcum", 0),
            fatalidadesSem = j.optInt("fatalidadesSem", 0),
            fatalidadesAcum = j.optInt("fatalidadesAcum", 0),
            pctAdmision = j.optString("pctAdmision", "100.00%"),
            pctPlaticas = j.optString("pctPlaticas", "100.00%"),
            pctMts = j.optString("pctMts", "100.00%"),
            acumCondicionesPrevias = j.optInt("acumCondicionesPrevias", 0),
            acumActosPrevios = j.optInt("acumActosPrevios", 0),
            crossDays = crossMap,
            findings = fList,
            history = hList
        )
    }

    fun copyImageToAppStorage(uri: Uri): String? {
        return try {
            val dir = File(context.filesDir, "images").apply { mkdirs() }
            val outFile = File(dir, "img_${System.currentTimeMillis()}.jpg")
            context.contentResolver.openInputStream(uri)?.use { input ->
                val bmp = BitmapFactory.decodeStream(input) ?: return null
                val maxDim = 1280
                val scaled = if (bmp.width > maxDim || bmp.height > maxDim) {
                    val ratio = minOf(maxDim.toFloat() / bmp.width, maxDim.toFloat() / bmp.height)
                    Bitmap.createScaledBitmap(bmp, (bmp.width * ratio).toInt(), (bmp.height * ratio).toInt(), true)
                } else bmp
                FileOutputStream(outFile).use { fos ->
                    scaled.compress(Bitmap.CompressFormat.JPEG, 85, fos)
                }
            }
            outFile.absolutePath
        } catch (_: Exception) {
            null
        }
    }

    fun saveSnapshotAndAdvanceWeek(p: ProjectData, advanceWeek: Boolean): ProjectData {
        val activeNow = p.findings.filter { !it.archived }
        val snapshot = SavedWeeklyReport(
            semana = p.semana,
            mes = p.mes,
            anio = p.anio,
            savedAt = "${todayFormatted()} ${nowTimeFormatted()}",
            diasSinAccidentes = p.diasSinAccidentes,
            avisos = p.avisos,
            crossDays = p.crossDays,
            findings = activeNow
        )
        val newHistory = listOf(snapshot) + p.history

        if (!advanceWeek) return p.copy(history = newHistory)

        var archivedActos = 0
        var archivedConds = 0
        val updatedFindings = p.findings.map { f ->
            if (!f.archived && p.autoArchiveOnNewWeek &&
                (f.status == FindingStatus.EXPIRADO || f.status == FindingStatus.CERRADO)
            ) {
                if (f.type == FindingType.ACTO) archivedActos++ else archivedConds++
                f.copy(archived = true, archivedWeek = p.semana)
            } else f
        }

        return p.copy(
            semana = p.semana + 1,
            incidentesAcum = p.incidentesAcum + p.incidentesSem,
            incidentesSem = 0,
            accidentesAcum = p.accidentesAcum + p.accidentesSem,
            accidentesSem = 0,
            fatalidadesAcum = p.fatalidadesAcum + p.fatalidadesSem,
            fatalidadesSem = 0,
            acumActosPrevios = p.acumActosPrevios + archivedActos,
            acumCondicionesPrevias = p.acumCondicionesPrevias + archivedConds,
            findings = updatedFindings,
            history = newHistory
        )
    }
}
