package com.jersafety.report

import android.app.DatePickerDialog
import android.app.TimePickerDialog
import android.content.Intent
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import java.io.File
import java.util.*

private val JerNavy = Color(0xFF0B3D7A)
private val JerOrange = Color(0xFFF59E0B)
private val JerBg = Color(0xFFF3F6FA)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme(colorScheme = lightColorScheme(primary = JerNavy, secondary = JerOrange, background = JerBg)) {
                JerSafetyApp()
            }
        }
    }
}

@Composable
fun JerSafetyApp() {
    val context = LocalContext.current
    val repo = remember { ReportRepository(context) }

    var workspace by remember { mutableStateOf(repo.loadWorkspace()) }
    val project = workspace.activeProject

    var currentTab by remember { mutableIntStateOf(0) }
    var editingFinding by remember { mutableStateOf<Finding?>(null) }
    var showProjectDialog by remember { mutableStateOf(false) }
    var showNextWeekDialog by remember { mutableStateOf(false) }

    fun saveWorkspace(newWs: AppWorkspace) {
        workspace = newWs
        repo.saveWorkspace(newWs)
    }

    fun updateActiveProject(updated: ProjectData) {
        val list = workspace.projects.map { if (it.id == updated.id) updated else it }
        saveWorkspace(workspace.copy(projects = list))
    }

    fun shareFile(file: File, mime: String, title: String) {
        try {
            val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = mime
                putExtra(Intent.EXTRA_STREAM, uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.startActivity(Intent.createChooser(intent, title))
        } catch (e: Exception) {
            Toast.makeText(context, "Error: ${e.message}", Toast.LENGTH_LONG).show()
        }
    }

    if (editingFinding != null) {
        InteractiveFindingPreviewEditor(
            initial = editingFinding!!,
            repo = repo,
            onSave = { saved ->
                val exists = project.findings.any { it.id == saved.id }
                val updated = if (exists) project.findings.map { if (it.id == saved.id) saved else it } else listOf(saved) + project.findings
                updateActiveProject(project.copy(findings = updated))
                editingFinding = null
            },
            onExportImage = { current ->
                shareFile(ReportRenderer.generateFindingImage(context, current), "image/png", "Compartir Ficha PNG")
            },
            onDelete = { del ->
                updateActiveProject(project.copy(findings = project.findings.filterNot { it.id == del.id }))
                editingFinding = null
            },
            onCancel = { editingFinding = null }
        )
        return
    }

    Scaffold(
        containerColor = JerBg,
        bottomBar = {
            NavigationBar(containerColor = Color.White) {
                NavigationBarItem(selected = currentTab == 0, onClick = { currentTab = 0 }, icon = { Icon(Icons.Default.Home, null) }, label = { Text("Resumen", fontSize = 10.sp) })
                NavigationBarItem(selected = currentTab == 1, onClick = { currentTab = 1 }, icon = { Icon(Icons.Default.Warning, null) }, label = { Text("Hallazgos", fontSize = 10.sp) })
                NavigationBarItem(selected = currentTab == 2, onClick = { currentTab = 2 }, icon = { Icon(Icons.Default.Dashboard, null) }, label = { Text("Tablero", fontSize = 10.sp) })
                NavigationBarItem(selected = currentTab == 3, onClick = { currentTab = 3 }, icon = { Icon(Icons.Default.History, null) }, label = { Text("Historial", fontSize = 10.sp) })
            }
        },
        floatingActionButton = {
            if (currentTab == 0 || currentTab == 1) {
                FloatingActionButton(
                    onClick = { editingFinding = Finding(area = project.name, weekCreated = project.semana) },
                    containerColor = JerOrange,
                    contentColor = JerNavy
                ) { Icon(Icons.Default.Add, contentDescription = "Nuevo Hallazgo") }
            }
        }
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            Surface(color = JerNavy, shadowElevation = 4.dp) {
                Row(
                    modifier = Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f).clickable { showProjectDialog = true }) {
                        Text("PROYECTO ACTIVO ▾", color = JerOrange, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                        Text(project.name, color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text("Semana ${project.semana} • ${project.mes} ${project.anio}", color = Color.White.copy(0.8f), fontSize = 12.sp)
                    }
                    FilledTonalButton(
                        onClick = { shareFile(ReportRenderer.generatePdfFromProject(context, project), "application/pdf", "Compartir PDF") },
                        colors = ButtonDefaults.filledTonalButtonColors(containerColor = JerOrange, contentColor = JerNavy)
                    ) {
                        Icon(Icons.Default.PictureAsPdf, null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("PDF", fontWeight = FontWeight.Bold)
                    }
                }
            }

            when (currentTab) {
                0 -> SummaryTab(
                    project = project,
                    onToggleAutoArchive = { updateActiveProject(project.copy(autoArchiveOnNewWeek = it)) },
                    onSaveSnapshotOnly = {
                        updateActiveProject(repo.saveSnapshotAndAdvanceWeek(project, advanceWeek = false))
                        Toast.makeText(context, "Reporte Semana ${project.semana} guardado en Historial", Toast.LENGTH_SHORT).show()
                    },
                    onAdvanceWeek = { showNextWeekDialog = true },
                    onExportPdf = { shareFile(ReportRenderer.generatePdfFromProject(context, project), "application/pdf", "Compartir PDF") }
                )
                1 -> FindingsTab(
                    findings = project.findings.filter { !it.archived },
                    onEdit = { editingFinding = it },
                    onExportImage = { shareFile(ReportRenderer.generateFindingImage(context, it), "image/png", "Compartir Ficha") },
                    onArchive = { f ->
                        val updated = project.findings.map { if (it.id == f.id) it.copy(archived = true, archivedWeek = project.semana) else it }
                        updateActiveProject(project.copy(findings = updated))
                    }
                )
                2 -> DashboardTab(project = project, repo = repo, onChange = { updateActiveProject(it) })
                3 -> HistoryAndArchiveTab(
                    project = project,
                    onExportSnapshotPdf = { snap ->
                        shareFile(ReportRenderer.generatePdfFromSnapshot(context, project, snap), "application/pdf", "Reporte Semana ${snap.semana}")
                    },
                    onExportFindingImage = { f ->
                        shareFile(ReportRenderer.generateFindingImage(context, f), "image/png", "Ficha PNG")
                    },
                    onRestoreFinding = { f ->
                        val updated = project.findings.map { if (it.id == f.id) it.copy(archived = false, archivedWeek = null) else it }
                        updateActiveProject(project.copy(findings = updated))
                    }
                )
            }
        }
    }

    if (showProjectDialog) {
        var newProjName by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showProjectDialog = false },
            title = { Text("Proyectos") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    workspace.projects.forEach { p ->
                        Row(
                            modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp))
                                .background(if (p.id == project.id) JerNavy.copy(0.12f) else Color.Transparent)
                                .clickable {
                                    saveWorkspace(workspace.copy(activeProjectId = p.id))
                                    showProjectDialog = false
                                }
                                .padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text(p.name, fontWeight = FontWeight.Bold, color = JerNavy, fontSize = 14.sp)
                                Text("Semana ${p.semana} • ${p.history.size} reportes guardados", fontSize = 11.sp, color = Color.Gray)
                            }
                            if (p.id == project.id) Icon(Icons.Default.CheckCircle, null, tint = JerNavy)
                        }
                    }
                    HorizontalDivider()
                    OutlinedTextField(
                        value = newProjName,
                        onValueChange = { newProjName = it },
                        label = { Text("Nuevo proyecto (ej. Planta Norte)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    enabled = newProjName.isNotBlank(),
                    onClick = {
                        val created = ProjectData(name = newProjName.trim(), semana = 1)
                        saveWorkspace(AppWorkspace(created.id, workspace.projects + created))
                        showProjectDialog = false
                    }
                ) { Text("Crear Proyecto") }
            },
            dismissButton = { TextButton(onClick = { showProjectDialog = false }) { Text("Cerrar") } }
        )
    }

    if (showNextWeekDialog) {
        val active = project.findings.filter { !it.archived }
        val toArchive = active.count { it.status == FindingStatus.EXPIRADO || it.status == FindingStatus.CERRADO }
        AlertDialog(
            onDismissRequest = { showNextWeekDialog = false },
            title = { Text("Cerrar Semana ${project.semana}") },
            text = {
                Text(
                    "1. Se guardará una copia completa de la Semana ${project.semana} en tu Historial.\n\n" +
                    if (project.autoArchiveOnNewWeek) {
                        "2. Control Automático: se archivarán $toArchive hallazgos (Expirados/Cerrados) y seguirán activos ${active.size - toArchive} pendientes en la Semana ${project.semana + 1}."
                    } else {
                        "2. Control Manual: pasarán todos los ${active.size} hallazgos a la Semana ${project.semana + 1}."
                    }
                )
            },
            confirmButton = {
                Button(onClick = {
                    updateActiveProject(repo.saveSnapshotAndAdvanceWeek(project, advanceWeek = true))
                    showNextWeekDialog = false
                }) { Text("Guardar y Avanzar") }
            },
            dismissButton = { TextButton(onClick = { showNextWeekDialog = false }) { Text("Cancelar") } }
        )
    }
}

@Composable
fun InteractiveFindingPreviewEditor(
    initial: Finding,
    repo: ReportRepository,
    onSave: (Finding) -> Unit,
    onExportImage: (Finding) -> Unit,
    onDelete: (Finding) -> Unit,
    onCancel: () -> Unit
) {
    val context = LocalContext.current
    var f by remember { mutableStateOf(initial) }
    var photoTarget by remember { mutableStateOf("hallazgo") }
    var showPhotoSourceDialog by remember { mutableStateOf(false) }
    var tempCameraUri by remember { mutableStateOf<Uri?>(null) }

    var editFieldTitle by remember { mutableStateOf<String?>(null) }
    var editFieldValue by remember { mutableStateOf("") }
    var editFieldApply by remember { mutableStateOf<(String) -> Unit>({}) }

    fun openTextEdit(title: String, current: String, onApply: (String) -> Unit) {
        editFieldTitle = title
        editFieldValue = current
        editFieldApply = onApply
    }

    fun pickDateTime(onResult: (String, String) -> Unit) {
        val cal = Calendar.getInstance()
        DatePickerDialog(context, { _, y, m, d ->
            val dateStr = formatDateFromPicker(y, m, d)
            TimePickerDialog(context, { _, h, min ->
                onResult(dateStr, "%02d:%02d".format(h, min))
            }, cal.get(Calendar.HOUR_OF_DAY), cal.get(Calendar.MINUTE), true).show()
        }, cal.get(Calendar.YEAR), cal.get(Calendar.MONTH), cal.get(Calendar.DAY_OF_MONTH)).show()
    }

    val galleryLauncher = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) {
            repo.copyImageToAppStorage(uri)?.let { saved ->
                f = if (photoTarget == "hallazgo") f.copy(fotoHallazgoPath = saved) else f.copy(fotoCorreccionPath = saved)
            }
        }
    }
    val cameraLauncher = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { ok ->
        if (ok && tempCameraUri != null) {
            repo.copyImageToAppStorage(tempCameraUri!!)?.let { saved ->
                f = if (photoTarget == "hallazgo") f.copy(fotoHallazgoPath = saved) else f.copy(fotoCorreccionPath = saved)
            }
        }
    }

    Column(Modifier.fillMaxSize().background(Color(0xFF1E293B))) {
        Surface(color = JerNavy) {
            Row(
                modifier = Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = 8.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                IconButton(onClick = onCancel) { Icon(Icons.Default.ArrowBack, null, tint = Color.White) }
                Text("Previsualizador Táctil", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                Row {
                    IconButton(onClick = { onExportImage(f) }) { Icon(Icons.Default.Image, "Exportar PNG", tint = JerOrange) }
                    Button(
                        onClick = { onSave(f) },
                        colors = ButtonDefaults.buttonColors(containerColor = JerOrange, contentColor = JerNavy)
                    ) { Text("Guardar", fontWeight = FontWeight.Bold) }
                }
            }
        }

        Text(
            "Toca la fecha, las fotos, las celdas o los círculos de estatus para editar directo",
            color = Color.White.copy(0.75f), fontSize = 11.sp, textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp)
        )

        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 10.dp, vertical = 4.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(Color.White)
                .padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Row(
                    modifier = Modifier.clip(RoundedCornerShape(6.dp)).background(JerBg)
                        .clickable { pickDateTime { d, t -> f = f.copy(fecha = d, hora = t) } }
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("FECHA: ${f.fecha} ${f.hora}", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = JerNavy)
                    Spacer(Modifier.width(4.dp))
                    Icon(Icons.Default.Edit, null, modifier = Modifier.size(12.dp), tint = JerOrange)
                }
                Text(
                    "POR: ${f.reportadoPor}",
                    fontSize = 10.sp, fontWeight = FontWeight.Bold, color = Color.DarkGray,
                    maxLines = 1, overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.clickable { openTextEdit("Reportado por", f.reportadoPor) { f = f.copy(reportadoPor = it) } }
                )
            }

            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Box(
                        modifier = Modifier.fillMaxWidth().background(JerNavy)
                            .clickable {
                                val next = if (f.type == FindingType.CONDICION) FindingType.ACTO else FindingType.CONDICION
                                f = f.copy(type = next)
                            }
                            .padding(vertical = 6.dp, horizontal = 6.dp)
                    ) {
                        Text("▲ ${f.type.label} ⇄", color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                    }

                    TouchablePhotoSlot(f.fotoHallazgoPath, "Tocar para Foto Hallazgo") {
                        photoTarget = "hallazgo"
                        showPhotoSourceDialog = true
                    }

                    TouchableTableCell("Situación", f.situacion.ifBlank { "Tocar para escribir..." }) {
                        openTextEdit("Situación detectada", f.situacion) { f = f.copy(situacion = it) }
                    }
                    TouchableTableCell("Área", f.area) {
                        openTextEdit("Área", f.area) { f = f.copy(area = it) }
                    }
                    if (f.type == FindingType.ACTO) {
                        TouchableTableCell("Personal", f.personalInvolucrado.ifBlank { "Tocar..." }) {
                            openTextEdit("Personal involucrado", f.personalInvolucrado) { f = f.copy(personalInvolucrado = it) }
                        }
                    }
                    TouchableTableCell("Responsable", f.responsableObra) {
                        openTextEdit("Responsable de obra", f.responsableObra) { f = f.copy(responsableObra = it) }
                    }
                }

                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Box(Modifier.fillMaxWidth().background(JerOrange).padding(vertical = 6.dp, horizontal = 6.dp)) {
                        Text("✓ CORRECCIÓN / MEJORA", color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                    }

                    TouchablePhotoSlot(f.fotoCorreccionPath, "Tocar para Foto Corrección") {
                        photoTarget = "correccion"
                        showPhotoSourceDialog = true
                    }

                    TouchableTableCell("Acción de mejora", f.accionMejora.ifBlank { "Tocar para escribir..." }) {
                        openTextEdit("Acción de mejora realizada", f.accionMejora) { f = f.copy(accionMejora = it) }
                    }
                    TouchableTableCell("Fecha corrección", "${f.fechaCorreccion} ${f.horaCorreccion}".trim()) {
                        pickDateTime { d, t -> f = f.copy(fechaCorreccion = d, horaCorreccion = t) }
                    }
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(20.dp))
                    .border(1.5.dp, JerNavy, RoundedCornerShape(20.dp))
                    .padding(horizontal = 8.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceEvenly
            ) {
                FindingStatus.entries.forEach { st ->
                    val selected = f.status == st
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.clickable {
                            val newDate = if (st == FindingStatus.CERRADO && f.fechaCorreccion == "PENDIENTE") todayFormatted() else f.fechaCorreccion
                            val newTime = if (st == FindingStatus.CERRADO && f.horaCorreccion.isBlank()) nowTimeFormatted() else f.horaCorreccion
                            f = f.copy(status = st, fechaCorreccion = newDate, horaCorreccion = newTime)
                        }
                    ) {
                        Box(
                            modifier = Modifier.size(26.dp).clip(CircleShape).background(Color(st.colorHex)),
                            contentAlignment = Alignment.Center
                        ) {
                            if (selected) Icon(Icons.Default.Check, null, tint = Color.White, modifier = Modifier.size(16.dp))
                        }
                        Spacer(Modifier.height(2.dp))
                        Text(st.label, fontSize = 8.sp, fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal, color = if (selected) Color.Black else Color.Gray)
                    }
                }
            }

            TextButton(onClick = { onDelete(f) }, modifier = Modifier.align(Alignment.CenterHorizontally)) {
                Text("Eliminar esta ficha", color = Color(0xFFDC2626), fontSize = 12.sp)
            }
        }
    }

    if (showPhotoSourceDialog) {
        AlertDialog(
            onDismissRequest = { showPhotoSourceDialog = false },
            title = { Text("Cambiar Fotografía") },
            text = { Text("¿De dónde quieres obtener la imagen?") },
            confirmButton = {
                Button(onClick = {
                    showPhotoSourceDialog = false
                    val tmp = File(context.cacheDir, "cam_${System.currentTimeMillis()}.jpg")
                    val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", tmp)
                    tempCameraUri = uri
                    cameraLauncher.launch(uri)
                }) { Text("Cámara") }
            },
            dismissButton = {
                OutlinedButton(onClick = {
                    showPhotoSourceDialog = false
                    galleryLauncher.launch("image/*")
                }) { Text("Galería") }
            }
        )
    }

    if (editFieldTitle != null) {
        AlertDialog(
            onDismissRequest = { editFieldTitle = null },
            title = { Text(editFieldTitle!!) },
            text = {
                OutlinedTextField(
                    value = editFieldValue,
                    onValueChange = { editFieldValue = it },
                    modifier = Modifier.fillMaxWidth(),
                    minLines = 2
                )
            },
            confirmButton = {
                Button(onClick = {
                    editFieldApply(editFieldValue)
                    editFieldTitle = null
                }) { Text("Aplicar") }
            },
            dismissButton = { TextButton(onClick = { editFieldTitle = null }) { Text("Cancelar") } }
        )
    }
}

@Composable
fun TouchablePhotoSlot(path: String?, placeholder: String, onClick: () -> Unit) {
    val bmp = remember(path) {
        if (!path.isNullOrBlank() && File(path).exists()) BitmapFactory.decodeFile(path)?.asImageBitmap() else null
    }
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(155.dp)
            .background(JerBg)
            .border(1.dp, Color.LightGray)
            .clickable { onClick() },
        contentAlignment = Alignment.Center
    ) {
        if (bmp != null) {
            Image(bitmap = bmp, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
        } else {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Icon(Icons.Default.AddAPhoto, null, tint = JerNavy, modifier = Modifier.size(28.dp))
                Text(placeholder, fontSize = 10.sp, color = Color.Gray, textAlign = TextAlign.Center)
            }
        }
    }
}

@Composable
fun TouchableTableCell(label: String, value: String, onClick: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().border(0.8.dp, Color.LightGray).clickable { onClick() }
    ) {
        Box(Modifier.width(74.dp).background(JerNavy).padding(6.dp)) {
            Text(label, color = Color.White, fontSize = 9.sp, fontWeight = FontWeight.Bold, lineHeight = 11.sp)
        }
        Box(Modifier.weight(1f).background(Color.White).padding(6.dp)) {
            Text(value, color = Color.Black, fontSize = 10.sp, lineHeight = 13.sp)
        }
    }
}

@Composable
fun SummaryTab(
    project: ProjectData,
    onToggleAutoArchive: (Boolean) -> Unit,
    onSaveSnapshotOnly: () -> Unit,
    onAdvanceWeek: () -> Unit,
    onExportPdf: () -> Unit
) {
    val active = project.findings.filter { !it.archived }
    val actos = active.count { it.type == FindingType.ACTO }
    val conds = active.count { it.type == FindingType.CONDICION }
    val cerrados = active.count { it.status == FindingStatus.CERRADO }
    val pendientes = active.count { it.status == FindingStatus.PENDIENTE || it.status == FindingStatus.EN_PROCESO }
    val expirados = active.count { it.status == FindingStatus.EXPIRADO }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            KpiBox("Actos Activos", actos.toString(), JerNavy, Modifier.weight(1f))
            KpiBox("Condiciones", conds.toString(), JerNavy, Modifier.weight(1f))
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            KpiBox("Cerrados", cerrados.toString(), Color(0xFF16A34A), Modifier.weight(1f))
            KpiBox("Pendientes", pendientes.toString(), Color(0xFFDC2626), Modifier.weight(1f))
            KpiBox("Expirados", expirados.toString(), Color(0xFF7C3AED), Modifier.weight(1f))
        }

        Card(colors = CardDefaults.cardColors(containerColor = Color.White)) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.weight(1f)) {
                        Text("Control de Archivo Automático", fontWeight = FontWeight.Bold, color = JerNavy)
                        Text("Al avanzar de semana archiva Expirados y Cerrados; mantiene Pendientes activos.", fontSize = 12.sp, color = Color.Gray)
                    }
                    Switch(checked = project.autoArchiveOnNewWeek, onCheckedChange = onToggleAutoArchive)
                }
                OutlinedButton(onClick = onSaveSnapshotOnly, modifier = Modifier.fillMaxWidth()) {
                    Icon(Icons.Default.Save, null)
                    Spacer(Modifier.width(8.dp))
                    Text("Guardar Copia de Semana ${project.semana} en Historial")
                }
                Button(onClick = onAdvanceWeek, modifier = Modifier.fillMaxWidth(), colors = ButtonDefaults.buttonColors(containerColor = JerOrange, contentColor = JerNavy)) {
                    Icon(Icons.Default.FastForward, null)
                    Spacer(Modifier.width(8.dp))
                    Text("Cerrar Semana ${project.semana} → Iniciar Sem. ${project.semana + 1}", fontWeight = FontWeight.Bold)
                }
            }
        }

        Button(onClick = onExportPdf, modifier = Modifier.fillMaxWidth().height(54.dp), colors = ButtonDefaults.buttonColors(containerColor = JerNavy)) {
            Icon(Icons.Default.PictureAsPdf, null)
            Spacer(Modifier.width(8.dp))
            Text("Generar Reporte PDF (${5 + active.size} diapositivas)", fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
fun KpiBox(label: String, value: String, color: Color, modifier: Modifier) {
    Card(modifier = modifier, colors = CardDefaults.cardColors(containerColor = Color.White)) {
        Column(Modifier.padding(14.dp).fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(value, fontSize = 26.sp, fontWeight = FontWeight.Bold, color = color)
            Text(label, fontSize = 11.sp, color = Color.Gray, textAlign = TextAlign.Center)
        }
    }
}

@Composable
fun FindingsTab(
    findings: List<Finding>,
    onEdit: (Finding) -> Unit,
    onExportImage: (Finding) -> Unit,
    onArchive: (Finding) -> Unit
) {
    var filter by remember { mutableStateOf("TODOS") }
    val filtered = remember(findings, filter) {
        when (filter) {
            "ACTOS" -> findings.filter { it.type == FindingType.ACTO }
            "CONDICIONES" -> findings.filter { it.type == FindingType.CONDICION }
            "PENDIENTES" -> findings.filter { it.status == FindingStatus.PENDIENTE || it.status == FindingStatus.EN_PROCESO }
            else -> findings
        }
    }

    Column(Modifier.fillMaxSize()) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf("TODOS", "ACTOS", "CONDICIONES", "PENDIENTES").forEach { tag ->
                FilterChip(selected = filter == tag, onClick = { filter = tag }, label = { Text(tag, fontSize = 11.sp) })
            }
        }
        if (filtered.isEmpty()) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text("Sin hallazgos activos. Toca + para crear una ficha.", color = Color.Gray)
            }
        } else {
            LazyColumn(contentPadding = PaddingValues(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                items(filtered, key = { it.id }) { item ->
                    Card(colors = CardDefaults.cardColors(containerColor = Color.White), modifier = Modifier.fillMaxWidth().clickable { onEdit(item) }) {
                        Column(Modifier.padding(14.dp)) {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Text(item.type.label, fontSize = 11.sp, fontWeight = FontWeight.Bold, color = JerNavy)
                                Box(Modifier.background(Color(item.status.colorHex), RoundedCornerShape(6.dp)).padding(horizontal = 8.dp, vertical = 2.dp)) {
                                    Text(item.status.label, color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                            Spacer(Modifier.height(6.dp))
                            Text(item.situacion.ifBlank { "(Toca para abrir el previsualizador)" }, maxLines = 2, overflow = TextOverflow.Ellipsis, fontWeight = FontWeight.Medium)
                            Text("${item.fecha} ${item.hora} • ${item.area}", fontSize = 11.sp, color = Color.Gray)
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                                TextButton(onClick = { onExportImage(item) }) { Text("Imagen PNG", fontSize = 12.sp, color = JerNavy) }
                                TextButton(onClick = { onArchive(item) }) { Text("Archivar", fontSize = 12.sp) }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun HistoryAndArchiveTab(
    project: ProjectData,
    onExportSnapshotPdf: (SavedWeeklyReport) -> Unit,
    onExportFindingImage: (Finding) -> Unit,
    onRestoreFinding: (Finding) -> Unit
) {
    var subTab by remember { mutableIntStateOf(0) }
    val archived = project.findings.filter { it.archived }

    Column(Modifier.fillMaxSize()) {
        Row(Modifier.fillMaxWidth().padding(12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(selected = subTab == 0, onClick = { subTab = 0 }, label = { Text("Reportes Semanales (${project.history.size})") })
            FilterChip(selected = subTab == 1, onClick = { subTab = 1 }, label = { Text("Fichas Archivadas (${archived.size})") })
        }

        if (subTab == 0) {
            if (project.history.isEmpty()) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text("Aún no hay semanas guardadas en este proyecto.", color = Color.Gray)
                }
            } else {
                LazyColumn(contentPadding = PaddingValues(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    items(project.history, key = { it.id }) { snap ->
                        Card(colors = CardDefaults.cardColors(containerColor = Color.White)) {
                            Row(Modifier.fillMaxWidth().padding(14.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                                Column(Modifier.weight(1f)) {
                                    Text("Semana ${snap.semana} • ${snap.mes} ${snap.anio}", fontWeight = FontWeight.Bold, color = JerNavy)
                                    Text("${snap.findings.size} fichas • Guardado: ${snap.savedAt}", fontSize = 11.sp, color = Color.Gray)
                                }
                                Button(onClick = { onExportSnapshotPdf(snap) }) { Text("PDF", fontSize = 12.sp) }
                            }
                        }
                    }
                }
            }
        } else {
            LazyColumn(contentPadding = PaddingValues(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                items(archived, key = { it.id }) { item ->
                    Card(colors = CardDefaults.cardColors(containerColor = Color.White)) {
                        Column(Modifier.padding(14.dp)) {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("${item.type.label} • Sem. ${item.archivedWeek ?: item.weekCreated}", fontSize = 11.sp, color = Color.Gray, fontWeight = FontWeight.Bold)
                                Text(item.status.label, fontSize = 11.sp, color = Color(item.status.colorHex), fontWeight = FontWeight.Bold)
                            }
                            Text(item.situacion.ifBlank { "(Sin descripción)" }, maxLines = 2, overflow = TextOverflow.Ellipsis)
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                                TextButton(onClick = { onExportFindingImage(item) }) { Text("PNG", fontSize = 12.sp, color = JerNavy) }
                                TextButton(onClick = { onRestoreFinding(item) }) { Text("Restaurar", fontSize = 12.sp) }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun DashboardTab(project: ProjectData, repo: ReportRepository, onChange: (ProjectData) -> Unit) {
    val coverPicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) repo.copyImageToAppStorage(uri)?.let { onChange(project.copy(coverPhotoPath = it)) }
    }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Card(colors = CardDefaults.cardColors(containerColor = Color.White)) {
            Column(Modifier.padding(14.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Text("CRUZ DE SEGURIDAD (Toca cada día)", fontWeight = FontWeight.Bold, color = JerNavy, fontSize = 14.sp)
                Text("Gris: Sin llenar • Verde: Seguro • Amarillo: Incidente • Rojo: Accidente", fontSize = 10.sp, color = Color.Gray)
                Spacer(Modifier.height(10.dp))
                val rows = listOf(
                    listOf(null, null, null, 1, 2, 3, null, null, null),
                    listOf(null, null, null, 4, 5, 6, null, null, null),
                    listOf(7, 8, 9, 10, 11, 12, 13, 14, 15),
                    listOf(16, 17, 18, 19, 20, 21, 22, 23, 24),
                    listOf(null, null, null, 25, 26, 27, null, null, null),
                    listOf(null, null, null, 28, 29, 30, null, 31, null)
                )
                rows.forEach { row ->
                    Row(horizontalArrangement = Arrangement.spacedBy(3.dp), modifier = Modifier.padding(vertical = 2.dp)) {
                        row.forEach { day ->
                            if (day == null) Spacer(Modifier.size(32.dp))
                            else {
                                val status = project.crossDays[day] ?: 0
                                val bg = when (status) { 1 -> Color(0xFF16A34A); 2 -> Color(0xFFEAB308); 3 -> Color(0xFFDC2626); else -> Color(0xFFE5E7EB) }
                                Box(
                                    modifier = Modifier.size(32.dp).clip(RoundedCornerShape(6.dp)).background(bg)
                                        .clickable { onChange(project.copy(crossDays = project.crossDays + (day to (status + 1) % 4))) },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(day.toString(), fontSize = 11.sp, fontWeight = FontWeight.Bold, color = if (status == 0) Color.Black else Color.White)
                                }
                            }
                        }
                    }
                }
            }
        }

        Card(colors = CardDefaults.cardColors(containerColor = Color.White)) {
            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("DATOS DEL PROYECTO", fontWeight = FontWeight.Bold, color = JerNavy)
                OutlinedTextField(value = project.name, onValueChange = { onChange(project.copy(name = it)) }, label = { Text("Nombre del Proyecto") }, modifier = Modifier.fillMaxWidth())
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = project.mes, onValueChange = { onChange(project.copy(mes = it.uppercase())) }, label = { Text("Mes") }, modifier = Modifier.weight(1f))
                    OutlinedTextField(value = project.semana.toString(), onValueChange = { onChange(project.copy(semana = it.toIntOrNull() ?: project.semana)) }, label = { Text("Semana") }, modifier = Modifier.weight(0.6f))
                    OutlinedTextField(value = project.anio, onValueChange = { onChange(project.copy(anio = it)) }, label = { Text("Año") }, modifier = Modifier.weight(0.6f))
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                    Text("Días sin accidentes: ${project.diasSinAccidentes}", fontWeight = FontWeight.Bold)
                    Row {
                        OutlinedButton(onClick = { if (project.diasSinAccidentes > 0) onChange(project.copy(diasSinAccidentes = project.diasSinAccidentes - 1)) }) { Text("-") }
                        Spacer(Modifier.width(6.dp))
                        Button(onClick = { onChange(project.copy(diasSinAccidentes = project.diasSinAccidentes + 1)) }) { Text("+") }
                    }
                }
                OutlinedTextField(value = project.avisos, onValueChange = { onChange(project.copy(avisos = it)) }, label = { Text("Avisos") }, modifier = Modifier.fillMaxWidth(), minLines = 2)
                OutlinedButton(onClick = { coverPicker.launch("image/*") }, modifier = Modifier.fillMaxWidth()) {
                    Text(if (project.coverPhotoPath == null) "Cargar Foto de Portada" else "Cambiar Foto de Portada")
                }
            }
        }
    }
}
