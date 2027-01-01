package com.example.ui.screens

import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.foundation.border
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import kotlinx.coroutines.launch
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.ai.TestState
import com.example.ai.TestViewModel
import com.example.ui.settings.SettingsViewModel
import com.example.models.Demographics
import com.example.models.TestResult
import com.example.ui.components.NexusCard
import com.example.ui.components.NexusPrimaryButton
import com.example.ui.theme.*
import com.example.utils.ReportGenerator
import kotlinx.coroutines.delay
import kotlin.random.Random

@Composable
private fun formatTestResultDate(timestamp: Long, timeFormat: String): String {
    val pattern = if (timeFormat == "12H") "dd/MM/yyyy hh:mm a" else "dd/MM/yyyy HH:mm"
    val sdf = java.text.SimpleDateFormat(pattern, java.util.Locale.getDefault())
    return sdf.format(java.util.Date(timestamp))
}

@Composable
fun TestScreen(viewModel: TestViewModel = viewModel(), settingsViewModel: SettingsViewModel = viewModel()) {
    val state by viewModel.currentState.collectAsState()
    
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(BgPrimary) // Absolute black base
    ) {
        when (state) {
            TestState.SELECTION -> {
                TestSelectionView(onSelectTest = { viewModel.selectTest(it) })
            }
            TestState.INTAKE -> IntakeForm(viewModel = viewModel, settingsViewModel = settingsViewModel, onStart = { n, s, a, sex, c, customId -> viewModel.startTest(n, s, a, sex, c, customId) })
            TestState.TESTING -> ActiveTestView(viewModel)
            TestState.PROCESSING -> ProcessingView()
            TestState.REPORT -> ReportReadyView(viewModel, settingsViewModel)
        }
    }
}

@Composable
fun TestSelectionView(onSelectTest: (String) -> Unit) {
    val lang = com.example.ui.i18n.LocalNexusStrings.current.langCode
    val allTests = com.example.data.TestCatalog.tests
    var selectedEngine by remember { mutableStateOf("DSM-5-TR") }
    
    val testsInEngine = allTests.filter { it.engine == selectedEngine }
    val allLabel = com.example.ui.i18n.tr(lang, "Todos", "All", "Alle", "Tous", "Todos", "Tutti")
    val categories = listOf(allLabel) + testsInEngine.map { it.category }.distinct().sorted()
    var selectedCategory by remember(lang) { mutableStateOf(allLabel) }
    var searchQuery by remember { mutableStateOf("") }

    LaunchedEffect(selectedEngine, lang) {
        selectedCategory = allLabel
    }

    val filteredTests = allTests.filter { test ->
        val matchesEngine = test.engine == selectedEngine
        val matchesCategory = selectedCategory == allLabel || test.category == selectedCategory
        val matchesSearch = searchQuery.isBlank() || 
                           test.title.contains(searchQuery, ignoreCase = true) || 
                           test.acronym.contains(searchQuery, ignoreCase = true) ||
                           test.description.contains(searchQuery, ignoreCase = true)
        matchesEngine && matchesCategory && matchesSearch
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(BgPrimary)
            .padding(top = 14.dp)
    ) {
        Column(modifier = Modifier.padding(horizontal = 24.dp)) {
            Text(
                com.example.ui.i18n.tr(lang, "Evaluación Clínica", "Clinical Assessment", "Klinische Bewertung", "Évaluation clinique", "Avaliação Clínica", "Valutazione Clinica"),
                style = Typography.headlineLarge.copy(fontSize = 26.sp, fontWeight = FontWeight.SemiBold, letterSpacing = (-0.5).sp),
                color = Color.White
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                com.example.ui.i18n.tr(lang, "Batería estandarizada DSM-5-TR (Texto Revisado) y CIE-11 para psicodiagnóstico.", "Standardized DSM-5-TR and ICD-11 psychodiagnostic battery.", "Standardisierte DSM-5-TR- und ICD-11-Testbatterie.", "Batterie standardisée DSM-5-TR et CIM-11.", "Bateria padronizada DSM-5-TR e CID-11.", "Batteria standardizzata DSM-5-TR e ICD-11."),
                style = Typography.bodyMedium,
                color = Color(0xFF9E9E9E)
            )
            Spacer(modifier = Modifier.height(18.dp))

            // Black and White Engine Selection Switcher
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(Color(0xFF111111))
                    .border(1.dp, Color(0xFF262626), RoundedCornerShape(14.dp))
                    .padding(4.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                listOf("DSM-5-TR", "CIE-11").forEach { engine ->
                    val isSelected = selectedEngine == engine
                    val countEngine = allTests.count { it.engine == engine }
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(8.dp))
                            .background(if (isSelected) Color.White else Color.Transparent)
                            .clickable { selectedEngine = engine }
                            .padding(vertical = 10.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "$engine ($countEngine ${com.example.ui.i18n.tr(lang, "tests", "tests", "Tests", "tests", "testes", "test")})",
                            color = if (isSelected) Color.Black else Color(0xFF888888),
                            style = Typography.labelLarge.copy(fontWeight = FontWeight.Bold)
                        )
                    }
                }
            }
            Spacer(modifier = Modifier.height(20.dp))
            
            // Search Bar
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(Color.Black)
                    .border(1.dp, Color.White.copy(alpha = 0.3f), RoundedCornerShape(12.dp))
                    .padding(horizontal = 16.dp, vertical = 14.dp)
            ) {
                androidx.compose.foundation.text.BasicTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    textStyle = Typography.bodyLarge.copy(color = Color.White),
                    cursorBrush = androidx.compose.ui.graphics.SolidColor(Color.White),
                    modifier = Modifier.fillMaxWidth(),
                    decorationBox = { innerTextField ->
                        if (searchQuery.isEmpty()) {
                            Text(com.example.ui.i18n.tr(lang, "Buscar por nombre, acrónimo o palabras clave...", "Search by name, acronym, or keywords...", "Nach Name, Kürzel oder Stichwort suchen...", "Rechercher par nom, acronyme ou mot-clé...", "Buscar por nome, sigla ou palavra-chave...", "Cerca per nome, acronimo o parola chiave..."), color = Color(0xFF666666), style = Typography.bodyMedium)
                        }
                        innerTextField()
                    }
                )
            }
            Spacer(modifier = Modifier.height(24.dp))
        }

        // Horizontal Category Row
        androidx.compose.foundation.lazy.LazyRow(
            contentPadding = PaddingValues(horizontal = 24.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(categories) { category ->
                val isSelected = category == selectedCategory
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(32.dp))
                        .background(if (isSelected) Color.White else Color.Black)
                        .border(
                            width = 1.dp,
                            color = if (isSelected) Color.White else Color.White.copy(alpha = 0.2f),
                            shape = RoundedCornerShape(32.dp)
                        )
                        .clickable { selectedCategory = category }
                        .padding(horizontal = 16.dp, vertical = 8.dp)
                ) {
                    Text(
                        text = category,
                        color = if (isSelected) Color.Black else Color(0xFF888888),
                        style = Typography.labelMedium.copy(fontWeight = FontWeight.Bold)
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(24.dp))

        // Grid of tests
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 24.dp, end = 24.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            items(filteredTests) { test ->
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(Color.Black)
                        .border(1.dp, Color.White.copy(alpha = 0.15f), RoundedCornerShape(16.dp))
                        .clickable { onSelectTest(test.acronym) }
                ) {
                    Row(
                        modifier = Modifier.padding(20.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .widthIn(min = 68.dp)
                                .height(48.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(Color.White)
                                .padding(horizontal = 8.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = test.acronym,
                                style = Typography.labelMedium.copy(fontSize = 11.sp, fontWeight = FontWeight.Bold),
                                color = Color.Black,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                        Spacer(modifier = Modifier.width(18.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = test.title, 
                                    style = Typography.bodyLarge.copy(fontWeight = FontWeight.Bold), 
                                    color = Color.White,
                                    modifier = Modifier.weight(1f, fill = false),
                                    maxLines = 1,
                                    overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                                )
                                if (com.example.clinical.ValidatedScalesEngine.isValidated(test.acronym)) {
                                    Box(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(6.dp))
                                            .background(Color(0xFF1E1E1E))
                                            .border(1.dp, Color(0xFF383838), RoundedCornerShape(6.dp))
                                            .padding(horizontal = 6.dp, vertical = 2.dp)
                                    ) {
                                        Text(
                                            text = com.example.ui.i18n.tr(lang, "OFICIAL", "OFFICIAL", "OFFIZIELL", "OFFICIEL", "OFICIAL", "UFFICIALE"),
                                            color = Color.White,
                                            fontSize = 9.sp,
                                            fontWeight = FontWeight.Bold,
                                            letterSpacing = 0.6.sp
                                        )
                                    }
                                }
                            }
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = test.description,
                                style = Typography.labelSmall.copy(lineHeight = 16.sp),
                                color = Color(0xFF888888),
                                maxLines = 2,
                                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun IntakeForm(viewModel: TestViewModel, settingsViewModel: SettingsViewModel = viewModel(), onStart: (String, String, Int, String, String, String?) -> Unit) {
    var isNewPatient by remember { mutableStateOf(false) }
    var selectedPatientForHistory by remember { mutableStateOf<Demographics?>(null) }
    
    var name by remember { mutableStateOf("") }
    var surname by remember { mutableStateOf("") }
    var age by remember { mutableStateOf("") }
    var sex by remember { mutableStateOf("M") }
    var cedula by remember { mutableStateOf("") }

    val savedList by viewModel.savedResults.collectAsState()
    val timeFormat by settingsViewModel.timeFormat.collectAsState()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .padding(top = 12.dp)
            .imePadding()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = { viewModel.backToSelection() },
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(Color.Black)
                    .border(1.dp, Color.White.copy(alpha = 0.2f), CircleShape)
            ) {
                Icon(Icons.Default.ArrowBack, contentDescription = "Atrás", tint = Color.White, modifier = Modifier.size(18.dp))
            }
            Spacer(modifier = Modifier.width(16.dp))
            val idLang = com.example.ui.i18n.LocalNexusStrings.current.langCode
            Column {
               Text(
                   text = com.example.ui.i18n.tr(idLang, "EXPEDIENTES CLÍNICOS", "CLINICAL RECORDS", "KLINISCHE AKTEN", "DOSSIERS CLINIQUES", "PRONTUÁRIOS CLÍNICOS", "CARTELLE CLINICHE"),
                   style = Typography.labelSmall.copy(letterSpacing = 2.sp, fontWeight = FontWeight.Bold, fontSize = 9.sp),
                   color = Color(0xFF888888)
               )
               Text(
                   text = com.example.ui.i18n.tr(idLang, "Gestión de Identidades", "Identity Management", "Identitätsverwaltung", "Gestion des Identités", "Gestão de Identidades", "Gestione Identità"),
                   style = Typography.headlineLarge.copy(fontSize = 22.sp, fontWeight = FontWeight.Bold),
                   color = Color.White
               )
            }
        }
        
        Spacer(modifier = Modifier.height(28.dp))
        
        // Modern Tab Switcher in Bold Stark Monochrome
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(Color.Black)
                .border(1.dp, Color.White.copy(alpha = 0.2f), RoundedCornerShape(12.dp))
                .padding(4.dp)
        ) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(8.dp))
                    .background(if (!isNewPatient) Color.White else Color.Black)
                    .clickable { isNewPatient = false }
                    .padding(vertical = 12.dp),
                contentAlignment = Alignment.Center
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Folder,
                        contentDescription = null,
                        tint = if (!isNewPatient) Color.Black else Color(0xFF666666),
                        modifier = Modifier.size(16.dp)
                    )
                    val tabLang = com.example.ui.i18n.LocalNexusStrings.current.langCode
                    Text(
                        text = com.example.ui.i18n.tr(tabLang, "EXPEDIENTES", "RECORDS", "AKTEN", "DOSSIERS", "PRONTUÁRIOS", "CARTELLE"),
                        style = Typography.labelSmall.copy(fontWeight = FontWeight.Bold, letterSpacing = 1.sp, fontSize = 10.sp),
                        color = if (!isNewPatient) Color.Black else Color(0xFF888888)
                    )
                }
            }
            Box(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(8.dp))
                    .background(if (isNewPatient) Color.White else Color.Black)
                    .clickable { isNewPatient = true }
                    .padding(vertical = 12.dp),
                contentAlignment = Alignment.Center
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.PersonAdd,
                        contentDescription = null,
                        tint = if (isNewPatient) Color.Black else Color(0xFF666666),
                        modifier = Modifier.size(16.dp)
                    )
                    val newTabLang = com.example.ui.i18n.LocalNexusStrings.current.langCode
                    Text(
                        text = com.example.ui.i18n.tr(newTabLang, "NUEVO EXPEDIENTE", "NEW RECORD", "NEUE AKTE", "NOUVEAU DOSSIER", "NOVO PRONTUÁRIO", "NUOVA CARTELLA"),
                        style = Typography.labelSmall.copy(fontWeight = FontWeight.Bold, letterSpacing = 1.sp, fontSize = 10.sp),
                        color = if (isNewPatient) Color.Black else Color(0xFF888888)
                    )
                }
            }
        }
        
        Spacer(modifier = Modifier.height(28.dp))
        
        if (!isNewPatient) {
            val patientForHistory = selectedPatientForHistory
            if (patientForHistory != null) {
                PatientDossierView(
                    viewModel = viewModel,
                    settingsViewModel = settingsViewModel,
                    patient = patientForHistory,
                    onBack = { selectedPatientForHistory = null },
                    onStartNewWithDemographics = { original ->
                        name = original.name
                        surname = original.surname
                        age = original.age.toString()
                        sex = original.sex
                        cedula = original.cedula
                        isNewPatient = true
                        selectedPatientForHistory = null
                    }
                )
            } else if (savedList.isEmpty()) {
                Box(modifier = Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(16.dp),
                        modifier = Modifier.padding(32.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.FolderOpen,
                            contentDescription = null,
                            tint = Color.White.copy(alpha = 0.2f),
                            modifier = Modifier.size(64.dp)
                        )
                        val emptyLang = com.example.ui.i18n.LocalNexusStrings.current.langCode
                        Text(
                            text = com.example.ui.i18n.tr(emptyLang, "No hay registros clínicos guardados.", "No clinical records saved yet.", "Keine klinischen Akten gespeichert.", "Aucun dossier clinique enregistré.", "Nenhum prontuário salvo.", "Nessuna cartella clinica salvata."),
                            color = Color(0xFF888888),
                            style = Typography.bodyMedium.copy(fontWeight = FontWeight.Bold)
                        )
                        Text(
                            text = com.example.ui.i18n.tr(emptyLang, "Seleccione la pestaña 'Nuevo Expediente' para crear el primer informe.", "Select 'New Record' to create the first report.", "Wähle 'Neue Akte', um den ersten Bericht zu erstellen.", "Sélectionnez 'Nouveau dossier' pour créer le premier rapport.", "Selecione 'Novo Prontuário' para criar o primeiro relatório.", "Seleziona 'Nuova Cartella' per creare il primo report."),
                            color = Color(0xFF555555),
                            style = Typography.bodySmall,
                            textAlign = androidx.compose.ui.text.style.TextAlign.Center
                        )
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxWidth().weight(1f).padding(horizontal = 24.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    items(savedList) { result ->
                        val p = result.demographics
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(Color(0xFF080808))
                                .border(1.dp, Color(0xFF161616), RoundedCornerShape(12.dp))
                                .clickable {
                                    selectedPatientForHistory = result.demographics
                                }
                                .padding(16.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(40.dp)
                                        .clip(CircleShape)
                                        .background(Color.White),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.MedicalServices,
                                        contentDescription = null,
                                        tint = Color.Black,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                                Spacer(modifier = Modifier.width(16.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "${p.name} ${p.surname}",
                                        style = Typography.bodyLarge.copy(fontWeight = FontWeight.Bold, fontSize = 16.sp),
                                        color = Color.White
                                    )
                                    val rowLang = com.example.ui.i18n.LocalNexusStrings.current.langCode
                                    Text(
                                        text = "ID: ${p.cedula.ifBlank { "N/A" }} | ${p.age} ${com.example.ui.i18n.tr(rowLang, "Años", "Yrs", "J.", "ans", "anos", "anni")} | ${if (p.sex == "F") com.example.ui.i18n.tr(rowLang, "FEMENINO", "FEMALE", "WEIBLICH", "FÉMININ", "FEMININO", "FEMMINILE") else com.example.ui.i18n.tr(rowLang, "MASCULINO", "MALE", "MÄNNLICH", "MASCULIN", "MASCULINO", "MASCHILE")}",
                                        style = Typography.labelSmall.copy(fontSize = 11.sp),
                                        color = Color.Gray
                                    )
                                }
                                IconButton(
                                    onClick = { viewModel.deleteResult(result) },
                                    modifier = Modifier
                                        .size(32.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Delete,
                                        contentDescription = "Eliminar Registro",
                                        tint = Color.Gray
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.height(12.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(6.dp))
                                        .background(Color(0xFF161616))
                                        .padding(horizontal = 8.dp, vertical = 4.dp)
                                ) {
                                    Text(
                                        text = result.testName.uppercase(),
                                        style = Typography.labelSmall.copy(fontWeight = FontWeight.Bold, fontSize = 9.sp, letterSpacing = 0.5.sp),
                                        color = Color.White
                                    )
                                }
                                Text(
                                    text = formatTestResultDate(result.timestamp, timeFormat),
                                    style = Typography.labelSmall.copy(fontSize = 10.sp),
                                    color = Color.Gray
                                )
                            }
                        }
                    }
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize().padding(horizontal = 24.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                    item {
                        val colors = OutlinedTextFieldDefaults.colors(
                            focusedContainerColor = Color.Black,
                            unfocusedContainerColor = Color.Black,
                            focusedTextColor = Color.White,
                            unfocusedTextColor = Color.White,
                            focusedBorderColor = Color.White,
                            unfocusedBorderColor = Color.White.copy(alpha = 0.15f),
                            focusedLabelColor = Color.White,
                            unfocusedLabelColor = Color(0xFF777777),
                            cursorColor = Color.White
                        )
                        
                        OutlinedTextField(
                            value = name,
                            onValueChange = { name = it },
                            label = { Text("Nombre del Paciente", style = Typography.bodyMedium) },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Default.Person,
                                    contentDescription = null,
                                    tint = Color.White.copy(alpha = 0.7f),
                                    modifier = Modifier.size(20.dp)
                                )
                            },
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(12.dp),
                            colors = colors,
                            singleLine = true
                        )
                        Spacer(modifier = Modifier.height(20.dp))
                        
                        OutlinedTextField(
                            value = surname,
                            onValueChange = { surname = it },
                            label = { Text("Apellidos del Paciente", style = Typography.bodyMedium) },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Default.Badge,
                                    contentDescription = null,
                                    tint = Color.White.copy(alpha = 0.7f),
                                    modifier = Modifier.size(20.dp)
                                )
                            },
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(12.dp),
                            colors = colors,
                            singleLine = true
                        )
                        Spacer(modifier = Modifier.height(20.dp))
                        
                        OutlinedTextField(
                            value = cedula,
                            onValueChange = { cedula = it },
                            label = { Text("Cédula / Identificación", style = Typography.bodyMedium) },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Default.Fingerprint,
                                    contentDescription = null,
                                    tint = Color.White.copy(alpha = 0.7f),
                                    modifier = Modifier.size(20.dp)
                                )
                            },
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(12.dp),
                            colors = colors,
                            singleLine = true
                        )
                        Spacer(modifier = Modifier.height(20.dp))
                        
                        OutlinedTextField(
                            value = age,
                            onValueChange = { age = it },
                            label = { Text("Edad (En Años)", style = Typography.bodyMedium) },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Default.CalendarToday,
                                    contentDescription = null,
                                    tint = Color.White.copy(alpha = 0.7f),
                                    modifier = Modifier.size(20.dp)
                                )
                            },
                            modifier = Modifier.fillMaxWidth(),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            shape = RoundedCornerShape(12.dp),
                            colors = colors,
                            singleLine = true
                        )
                        Spacer(modifier = Modifier.height(28.dp))

                        Text(
                            text = "GÉNERO DETERMINADO",
                            style = Typography.labelSmall.copy(color = Color.White, fontWeight = FontWeight.Bold, letterSpacing = 1.5.sp, fontSize = 10.sp),
                            modifier = Modifier.align(Alignment.Start).padding(start = 4.dp, bottom = 12.dp)
                        )
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                            // Male Option
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                     .clip(RoundedCornerShape(12.dp))
                                    .background(if (sex == "M") Color.White else Color.Black)
                                    .border(
                                        width = 1.dp,
                                        color = if (sex == "M") Color.White else Color.White.copy(alpha = 0.2f),
                                        shape = RoundedCornerShape(12.dp)
                                    )
                                    .clickable { sex = "M" }
                                    .padding(vertical = 16.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Male,
                                        contentDescription = null,
                                        tint = if (sex == "M") Color.Black else Color(0xFF666666),
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Text(
                                        text = "Masculino",
                                        color = if (sex == "M") Color.Black else Color(0xFF888888),
                                        fontWeight = FontWeight.Bold,
                                        style = Typography.bodyMedium
                                    )
                                }
                            }
                            // Female Option
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(if (sex == "F") Color.White else Color.Black)
                                    .border(
                                        width = 1.dp,
                                        color = if (sex == "F") Color.White else Color.White.copy(alpha = 0.2f),
                                        shape = RoundedCornerShape(12.dp)
                                    )
                                    .clickable { sex = "F" }
                                    .padding(vertical = 16.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Female,
                                        contentDescription = null,
                                        tint = if (sex == "F") Color.Black else Color(0xFF666666),
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Text(
                                        text = "Femenino",
                                        color = if (sex == "F") Color.Black else Color(0xFF888888),
                                        fontWeight = FontWeight.Bold,
                                        style = Typography.bodyMedium
                                    )
                                }
                            }
                        }
                        
                        val isFormComplete = name.isNotBlank() && surname.isNotBlank() && cedula.isNotBlank() && age.isNotBlank() && age.toIntOrNull() != null
                        var consentAccepted by remember { mutableStateOf(false) }

                        if (isFormComplete) {
                            Spacer(modifier = Modifier.height(24.dp))

                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(Color(0xFF0D0D0D))
                                    .border(1.dp, Color.White.copy(alpha = 0.16f), RoundedCornerShape(16.dp))
                                    .padding(18.dp),
                                verticalArrangement = Arrangement.spacedBy(14.dp)
                            ) {
                                Text(
                                    text = "CONSENTIMIENTO INFORMADO Y REGISTRO",
                                    style = Typography.labelSmall.copy(
                                        color = Color.White,
                                        fontWeight = FontWeight.Bold,
                                        letterSpacing = 1.sp,
                                        fontSize = 11.sp
                                    )
                                )

                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { consentAccepted = !consentAccepted },
                                    verticalAlignment = Alignment.Top
                                ) {
                                    Checkbox(
                                        checked = consentAccepted,
                                        onCheckedChange = { consentAccepted = it },
                                        colors = CheckboxDefaults.colors(
                                            checkedColor = Color.White,
                                            checkmarkColor = Color.Black,
                                            uncheckedColor = Color(0xFF888888)
                                        )
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = "Confirmo que los datos ingresados son correctos y que el evaluado autoriza la aplicación de esta escala psicométrica con fines de orientación o documentación clínica. Sus resultados no sustituyen un diagnóstico médico integral.",
                                        style = Typography.bodySmall.copy(color = Color(0xFFB5B5B5), lineHeight = 18.sp),
                                        modifier = Modifier.padding(top = 10.dp)
                                    )
                                }

                                Button(
                                    onClick = {
                                        val recordCode = com.example.models.Demographics.generateBioId(
                                            name,
                                            surname,
                                            cedula,
                                            age.toIntOrNull() ?: 0
                                        )
                                        onStart(name.trim(), surname.trim(), age.toInt(), sex, cedula.trim(), recordCode)
                                    },
                                    enabled = consentAccepted,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(50.dp),
                                    shape = RoundedCornerShape(12.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = Color.White,
                                        contentColor = Color.Black,
                                        disabledContainerColor = Color(0xFF262626),
                                        disabledContentColor = Color(0xFF777777)
                                    )
                                ) {
                                    Text(
                                        text = "Confirmar datos e iniciar evaluación",
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 14.sp
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.height(28.dp))
                        } else {
                            Spacer(modifier = Modifier.height(24.dp))

                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(Color(0xFF0D0D0D))
                                    .border(1.dp, Color.White.copy(alpha = 0.1f), RoundedCornerShape(12.dp))
                                    .padding(18.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "Complete nombre, apellido, documento de identidad y edad para iniciar la evaluación.",
                                    style = Typography.bodySmall.copy(color = Color(0xFF888888), fontSize = 12.sp),
                                    textAlign = androidx.compose.ui.text.style.TextAlign.Center
                                )
                            }
                            Spacer(modifier = Modifier.height(28.dp))
                        }
                    }
                }
            }
        }
    }

@Composable
fun ActiveTestView(viewModel: TestViewModel) {
    val qIndex by viewModel.currentQuestionIndex.collectAsState()
    val totalQuestions = viewModel.questions.size
    val currentQuestion = viewModel.questions[qIndex]
    
    // Modern smooth chart animation
    var dataPoints by remember { mutableStateOf(List(20) { Random.nextFloat() * 0.5f + 0.25f }) }
    LaunchedEffect(qIndex) {
        dataPoints = dataPoints.drop(1) + (Random.nextFloat() * 0.5f + 0.25f)
    }

    val scrollState = rememberScrollState()

    // Scroll back to top when question changes
    LaunchedEffect(qIndex) {
        scrollState.animateScrollTo(0)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .padding(top = 16.dp, bottom = 24.dp)
            .verticalScroll(scrollState)
    ) {
        // Professional medical-themed active header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text(
                    text = "ID CLINICO EXPEDIENTE",
                    style = Typography.labelSmall.copy(fontSize = 9.sp, letterSpacing = 2.sp, fontWeight = FontWeight.Bold),
                    color = Color.Gray
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = viewModel.demographics?.id ?: "NEX-DX",
                    style = Typography.bodyMedium.copy(fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace, fontWeight = FontWeight.Bold),
                    color = Color.White
                )
            }
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .background(Color.Black)
                    .border(1.dp, Color.White.copy(alpha = 0.35f), RoundedCornerShape(8.dp))
                    .clickable { viewModel.reset() }
                    .padding(horizontal = 10.dp, vertical = 6.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = "Cancelar Test",
                        tint = Color.White,
                        modifier = Modifier.size(12.dp)
                    )
                    Text(
                        text = "CANCELAR TEST",
                        style = Typography.labelSmall.copy(fontSize = 9.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp),
                        color = Color.White
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        // Wave Monitor Box
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp)
                .height(96.dp)
                .clip(RoundedCornerShape(16.dp))
                .border(1.dp, Color.White.copy(alpha = 0.25f), RoundedCornerShape(16.dp))
                .background(Color(0xFF070707))
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val width = size.width
                val height = size.height

                // Draw Bio-Grid Lines for Biomedical Aesthetic
                val gridColor = Color.White.copy(alpha = 0.08f)
                val strokeWidthIdx = 1.dp.toPx()
                val horizontalLines = 4
                for (i in 1..horizontalLines) {
                    val y = (height / (horizontalLines + 1)) * i
                    drawLine(gridColor, Offset(0f, y), Offset(width, y), strokeWidthIdx)
                }
                val verticalLines = 12
                for (i in 1..verticalLines) {
                    val x = (width / (verticalLines + 1)) * i
                    drawLine(gridColor, Offset(x, 0f), Offset(x, height), strokeWidthIdx)
                }

                // Smooth graph tracing
                val stepX = width / (dataPoints.size - 1)
                val path = Path()
                dataPoints.forEachIndexed { index, value ->
                    val x = index * stepX
                    val y = height - (value * height)
                    if (index == 0) path.moveTo(x, y) else path.lineTo(x, y)
                }

                drawPath(path = path, color = Color.White, style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round))
                
                val fillPath = Path().apply {
                    addPath(path)
                    lineTo(width, height)
                    lineTo(0f, height)
                    close()
                }
                drawPath(path = fillPath, brush = androidx.compose.ui.graphics.Brush.verticalGradient(listOf(Color.White.copy(alpha=0.12f), Color.Transparent)))
            }

            // Real-time label
            Row(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                val infiniteTransition = rememberInfiniteTransition(label = "pulse")
                val alpha by infiniteTransition.animateFloat(
                    initialValue = 0.2f,
                    targetValue = 1.0f,
                    animationSpec = infiniteRepeatable(
                        animation = tween(800, easing = LinearEasing),
                        repeatMode = RepeatMode.Reverse
                    ),
                    label = "pulse_alpha"
                )
                Box(
                    modifier = Modifier
                        .size(6.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = alpha))
                )
                Text(
                    text = "BIO-MONITOR COGNITIVO SEÑAL ACTIVA",
                    style = Typography.labelSmall.copy(fontSize = 8.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp),
                    color = Color.White
                )
            }
        }

        Spacer(modifier = Modifier.height(24.dp))

        // Progress bar container
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp)
                .clip(RoundedCornerShape(12.dp))
                .border(1.dp, Color.White.copy(alpha = 0.15f), RoundedCornerShape(12.dp))
                .background(Color.Black)
                .padding(16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "EVALUANDO: ${viewModel.selectedTestName.uppercase()}",
                    style = Typography.labelSmall.copy(fontWeight = FontWeight.Bold, letterSpacing = 1.sp),
                    color = Color.White
                )
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(4.dp))
                        .background(Color.White)
                        .padding(horizontal = 6.dp, vertical = 2.dp)
                ) {
                    Text(
                        text = "REACTIVO ${qIndex + 1} DE $totalQuestions",
                        style = Typography.labelSmall.copy(fontSize = 9.sp, fontWeight = FontWeight.Bold),
                        color = Color.Black
                    )
                }
            }
            Spacer(modifier = Modifier.height(10.dp))
            Box(modifier = Modifier.fillMaxWidth().height(4.dp).background(Color(0xFF222222), RoundedCornerShape(2.dp))) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth((qIndex + 1).toFloat() / totalQuestions)
                        .height(4.dp)
                        .background(Color.White, RoundedCornerShape(2.dp))
                )
            }
        }

        Spacer(modifier = Modifier.height(24.dp))

        // Question Statement Column
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp)
                .clip(RoundedCornerShape(20.dp))
                .border(1.dp, Color.White.copy(alpha = 0.25f), RoundedCornerShape(20.dp))
                .background(Color.Black)
                .padding(24.dp)
        ) {
            val activeScale = viewModel.activeScaleDefinition
            Text(
                text = activeScale?.officialName?.uppercase() ?: "ENUNCIADO CLÍNICO",
                style = Typography.labelSmall.copy(color = Color.Gray, letterSpacing = 1.2.sp),
                modifier = Modifier.padding(bottom = 6.dp)
            )
            if (activeScale != null) {
                Text(
                    text = activeScale.instruction,
                    style = Typography.bodyMedium.copy(fontSize = 12.sp, lineHeight = 17.sp),
                    color = TextSecondary,
                    modifier = Modifier.padding(bottom = 12.dp)
                )
            }
            Text(
                text = currentQuestion.text,
                style = Typography.headlineMedium.copy(fontSize = 18.sp, fontWeight = FontWeight.Bold, lineHeight = 26.sp),
                color = Color.White
            )
        }

        Spacer(modifier = Modifier.height(20.dp))

        // Answers / Options
        Column(
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 24.dp, end = 24.dp, bottom = 16.dp)
        ) {
            currentQuestion.options.forEachIndexed { index, option ->
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(Color.Black)
                        .border(1.dp, Color.White.copy(alpha = 0.15f), RoundedCornerShape(16.dp))
                        .clickable { viewModel.submitAnswer(index) }
                        .padding(16.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(32.dp)
                                .clip(CircleShape)
                                .background(Color.White)
                                .border(1.dp, Color.White, CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = ('A' + index).toString(),
                                style = Typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                color = Color.Black
                            )
                        }
                        Text(
                            text = option, 
                            color = Color.White, 
                            style = Typography.bodyLarge.copy(fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun ProcessingView() {
    val infiniteTransition = rememberInfiniteTransition(label = "processing")
    val alpha by infiniteTransition.animateFloat(
        initialValue = 0.2f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(animation = tween(1000), repeatMode = RepeatMode.Reverse),
        label = "alpha"
    )

    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Box(
                modifier = Modifier
                    .size(100.dp)
                    .background(Color.White.copy(alpha = alpha), shape = RoundedCornerShape(50.dp))
            )
            Spacer(modifier = Modifier.height(32.dp))
            Text("PROCESANDO TELEMETRÍA", style = Typography.labelMedium.copy(letterSpacing = 2.sp), color = TextSecondary)
            Spacer(modifier = Modifier.height(8.dp))
            Text("AI Insights Engine Activo", style = Typography.bodyLarge, color = TextTertiary)
        }
    }
}

@Composable
fun ReportReadyView(viewModel: TestViewModel, settingsViewModel: SettingsViewModel = viewModel()) {
    val result = viewModel.finalResult.collectAsState().value ?: return
    val context = LocalContext.current
    val demographics = result.demographics
    val savedList by viewModel.savedResults.collectAsState()
    val currentIndex = savedList.indexOfFirst { it.demographics.id == result.demographics.id }
    val timeFormat by settingsViewModel.timeFormat.collectAsState()

    var excludeSomatics by remember { mutableStateOf(false) }
    var cie11Enabled by remember { mutableStateOf(false) }
    var digitalStamp by remember { mutableStateOf(true) }
    var supervisorNotes by remember { mutableStateOf("") }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .padding(top = 16.dp)
    ) {
        // Clinical Top Navigation Header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = { viewModel.backToIntake() }) {
                Icon(Icons.Default.ArrowBack, contentDescription = "Atrás", tint = Color.White)
            }
            Spacer(modifier = Modifier.width(8.dp))
            Column {
                Text(
                    text = "VISOR DE EXPEDIENTES",
                    style = Typography.labelSmall.copy(letterSpacing = 2.sp, fontSize = 10.sp, fontWeight = FontWeight.Bold),
                    color = TextSecondary
                )
                Text(
                    text = "Dossier Clínico Digital",
                    style = Typography.headlineSmall.copy(fontSize = 18.sp, fontWeight = FontWeight.Bold),
                    color = Color.White
                )
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        // Session History Traverser / Pagination Bar
        if (savedList.size > 1 && currentIndex >= 0) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(Color.Black)
                    .border(1.dp, Color.White.copy(alpha = 0.2f), RoundedCornerShape(12.dp))
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Previous (Older Record, since list is sorted by descending, index+1 is older)
                IconButton(
                    onClick = {
                        if (currentIndex + 1 < savedList.size) {
                            viewModel.viewSavedResult(savedList[currentIndex + 1])
                        }
                    },
                    enabled = currentIndex + 1 < savedList.size,
                    colors = IconButtonDefaults.iconButtonColors(
                        contentColor = Color.White,
                        disabledContentColor = Color.White.copy(alpha = 0.15f)
                    )
                ) {
                    Icon(
                        imageVector = Icons.Default.ChevronLeft,
                        contentDescription = "Anterior",
                        modifier = Modifier.size(24.dp)
                    )
                }

                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = "HISTORIAL CLÍNICO CONTINUO",
                        style = Typography.labelSmall.copy(
                            letterSpacing = 1.sp, 
                            fontWeight = FontWeight.Bold, 
                            fontSize = 9.sp
                        ),
                        color = Color.Gray
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = "Dossier ${currentIndex + 1} de ${savedList.size}",
                        style = Typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                        color = Color.White
                    )
                }

                // Next (Newer Record, index-1 is newer)
                IconButton(
                    onClick = {
                        if (currentIndex - 1 >= 0) {
                            viewModel.viewSavedResult(savedList[currentIndex - 1])
                        }
                    },
                    enabled = currentIndex - 1 >= 0,
                    colors = IconButtonDefaults.iconButtonColors(
                        contentColor = Color.White,
                        disabledContentColor = Color.White.copy(alpha = 0.15f)
                    )
                ) {
                    Icon(
                        imageVector = Icons.Default.ChevronRight,
                        contentDescription = "Siguiente",
                        modifier = Modifier.size(24.dp)
                    )
                }
            }
            Spacer(modifier = Modifier.height(8.dp))
        }

        // Document Body
        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentPadding = PaddingValues(start = 24.dp, top = 16.dp, end = 24.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp)
        ) {
            // Demographics Banner Card
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(Color.Black)
                        .border(1.dp, Color.White.copy(alpha = 0.15f), RoundedCornerShape(16.dp))
                        .padding(20.dp)
                ) {
                    Column {
                        Row(
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "HISTORIAL DEL EXPEDIENTE",
                                style = Typography.labelSmall.copy(letterSpacing = 1.sp, color = Color(0xFF888888), fontWeight = FontWeight.Bold),
                            )
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(Color.Black)
                                    .border(1.dp, Color.White.copy(alpha = 0.25f), RoundedCornerShape(8.dp))
                                    .padding(horizontal = 8.dp, vertical = 4.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Lock,
                                        contentDescription = "ID Criptográfico",
                                        tint = Color.White,
                                        modifier = Modifier.size(11.dp)
                                    )
                                    Text(
                                        text = demographics.id,
                                        style = Typography.labelSmall.copy(
                                            fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace,
                                            fontWeight = FontWeight.Bold,
                                            color = Color.White,
                                            fontSize = 10.sp,
                                            letterSpacing = 0.5.sp
                                        )
                                    )
                                }
                            }
                        }
                        Spacer(modifier = Modifier.height(12.dp))
                        Text(
                            text = "${demographics.name} ${demographics.surname}",
                            style = Typography.headlineSmall.copy(fontWeight = FontWeight.Bold, color = Color.White, fontSize = 22.sp)
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(Color.Black)
                                    .border(1.dp, Color.White.copy(alpha = 0.2f), RoundedCornerShape(6.dp))
                                    .padding(horizontal = 8.dp, vertical = 3.dp)
                            ) {
                                Text(
                                    text = "Edad: ${demographics.age} Años",
                                    style = Typography.labelSmall.copy(fontSize = 11.sp, fontWeight = FontWeight.SemiBold),
                                    color = Color.White
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(Color.Black)
                                    .border(1.dp, Color.White.copy(alpha = 0.2f), RoundedCornerShape(6.dp))
                                    .padding(horizontal = 8.dp, vertical = 3.dp)
                            ) {
                                Text(
                                    text = "Cédula: ${demographics.cedula.ifBlank { "NEX-ID" }}",
                                    style = Typography.labelSmall.copy(fontSize = 11.sp, fontWeight = FontWeight.SemiBold),
                                    color = Color.White
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(Color.Black)
                                    .border(1.dp, Color.White.copy(alpha = 0.2f), RoundedCornerShape(6.dp))
                                    .padding(horizontal = 8.dp, vertical = 3.dp)
                            ) {
                                Text(
                                    text = "Sexo: ${if (demographics.sex == "F") "Femenino" else "Masculino"}",
                                    style = Typography.labelSmall.copy(fontSize = 11.sp, fontWeight = FontWeight.SemiBold),
                                    color = Color.White
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(14.dp))
                        Divider(color = Color.White.copy(alpha = 0.15f), thickness = 1.dp)
                        Spacer(modifier = Modifier.height(12.dp))
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "Instrumento: ${result.testName}",
                                style = Typography.labelSmall.copy(fontWeight = FontWeight.Bold, color = Color.White)
                            )
                            Text(
                                text = formatTestResultDate(result.timestamp, timeFormat),
                                style = Typography.labelSmall,
                                color = TextSecondary
                            )
                        }
                    }
                }
            }

            // Dynamic Clinical Profile Metrics
            item {
                val totalS = result.answers.values.sum()
                val maxS = result.answers.size * 4
                val scorePct = if (maxS > 0) (totalS.toFloat() / maxS * 100).toInt() else 0
                val dysfunctionPct = (scorePct * 0.9f + 10).toInt().coerceIn(0, 100)
                val resiliencePct = (100 - scorePct).coerceIn(0, 100)

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(Color.Black)
                        .border(1.dp, Color.White.copy(alpha = 0.15f), RoundedCornerShape(16.dp))
                        .padding(20.dp)
                ) {
                    Text(
                        text = "PERFIL BIOMÉTRICO Y CARGA SINTOMÁTICA",
                        style = Typography.labelSmall.copy(letterSpacing = 1.sp, color = Color(0xFF888888), fontWeight = FontWeight.Bold),
                    )
                    Spacer(modifier = Modifier.height(16.dp))

                    // Indicator 1: Severidad Sintomática
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Severidad Sintomatológica General",
                            style = Typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                            color = Color.White
                        )
                        Text(
                            text = "$scorePct%",
                            style = Typography.bodyMedium.copy(fontWeight = FontWeight.Bold, fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace),
                            color = Color.White
                        )
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Box(modifier = Modifier.fillMaxWidth().height(6.dp).background(Color(0xFF222222), RoundedCornerShape(3.dp))) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(scorePct / 100f)
                                .height(6.dp)
                                .background(Color.White, RoundedCornerShape(3.dp))
                        )
                    }

                    Spacer(modifier = Modifier.height(18.dp))

                    // Indicator 2: Afectación Funcional
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Índice de Afectación Funcional",
                            style = Typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                            color = Color.White
                        )
                        Text(
                            text = "$dysfunctionPct%",
                            style = Typography.bodyMedium.copy(fontWeight = FontWeight.Bold, fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace),
                            color = Color.White
                        )
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Box(modifier = Modifier.fillMaxWidth().height(6.dp).background(Color(0xFF222222), RoundedCornerShape(3.dp))) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(dysfunctionPct / 100f)
                                .height(6.dp)
                                .background(Color.White, RoundedCornerShape(3.dp))
                        )
                    }

                    Spacer(modifier = Modifier.height(18.dp))

                    // Indicator 3: Resiliencia Clave Basal
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Índice de Resiliencia Adaptativa",
                            style = Typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                            color = Color.White
                        )
                        Text(
                            text = "$resiliencePct%",
                            style = Typography.bodyMedium.copy(fontWeight = FontWeight.Bold, fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace),
                            color = Color.White
                        )
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Box(modifier = Modifier.fillMaxWidth().height(6.dp).background(Color(0xFF222222), RoundedCornerShape(3.dp))) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(resiliencePct / 100f)
                                .height(6.dp)
                                .background(Color.White, RoundedCornerShape(3.dp))
                        )
                    }
                }
            }

            // Real on-screen analysis text (Diagnostic Report)
            if (result.aiAnalysis != null) {
                // I. Diagnosis & Clinical Orientation
                item {
                    Column {
                        Text(
                            text = "I. ORIENTACIÓN CLÍNICA (DSM-5-TR)",
                            style = Typography.labelMedium.copy(fontWeight = FontWeight.Bold, letterSpacing = 1.sp),
                            color = Color.White
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(Color.Black)
                                .border(1.dp, Color.White.copy(alpha = 0.2f), RoundedCornerShape(12.dp))
                                .padding(18.dp)
                        ) {
                            Text(
                                text = result.aiAnalysis.orientation,
                                style = Typography.bodyMedium.copy(lineHeight = 22.sp),
                                color = Color.White
                            )
                        }
                    }
                }

                // II. Recommendations & Plans
                item {
                    Column {
                        Text(
                            text = "II. RECOMENDACIONES TERAPÉUTICAS",
                            style = Typography.labelMedium.copy(fontWeight = FontWeight.Bold, letterSpacing = 1.sp),
                            color = Color.White
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(Color.Black)
                                .border(1.dp, Color.White.copy(alpha = 0.2f), RoundedCornerShape(12.dp))
                                .padding(18.dp)
                        ) {
                            Text(
                                text = result.aiAnalysis.recommendations,
                                style = Typography.bodyMedium.copy(lineHeight = 22.sp),
                                color = Color.White
                            )
                        }
                    }
                }

                // III. Danger / Safety Warning Alert Box (Stark Minimalist Monochrome Style)
                if (result.aiAnalysis.diagnosisWarning != null) {
                    item {
                        Column {
                            Text(
                                text = "III. ADVERTENCIA DE SEGURIDAD ÉTICA CLÍNICA",
                                style = Typography.labelMedium.copy(fontWeight = FontWeight.Bold, letterSpacing = 1.sp),
                                color = Color.White
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(Color.Black)
                                    .border(2.dp, Color.White, RoundedCornerShape(12.dp))
                                    .padding(20.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(16.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Warning,
                                        contentDescription = "Alerta Clínica",
                                        tint = Color.White,
                                        modifier = Modifier.size(28.dp)
                                    )
                                    Text(
                                        text = result.aiAnalysis.diagnosisWarning,
                                        style = Typography.bodyMedium.copy(lineHeight = 22.sp, fontWeight = FontWeight.Bold),
                                        color = Color.White,
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Precision Clinical Controls Panel (Black-and-White)
            item {
                Spacer(modifier = Modifier.height(16.dp))
                Column {
                    Text(
                        text = "IV. CONTROLES CLÍNICOS DE ALTA PRECISIÓN",
                        style = Typography.labelMedium.copy(fontWeight = FontWeight.Bold, letterSpacing = 1.sp),
                        color = Color.White
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(Color.Black)
                            .border(1.dp, Color.White.copy(alpha = 0.2f), RoundedCornerShape(12.dp))
                            .padding(18.dp)
                    ) {
                        Column {
                            Text(
                                text = "Opciones diagnósticas in situ para personalizar y auditar el expediente de manera profesional.",
                                style = Typography.bodySmall.copy(color = Color.White.copy(alpha = 0.5f), fontSize = 10.sp)
                            )
                            Spacer(modifier = Modifier.height(14.dp))

                            // Control 1: Clinical Somatic Exclusion
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Exclusión Somática Activa",
                                        color = Color.White,
                                        style = Typography.bodySmall.copy(fontWeight = FontWeight.Bold, fontSize = 11.sp)
                                    )
                                    Text(
                                        text = "Certifica descarte formal de causas médicas directas.",
                                        color = Color.White.copy(alpha = 0.5f),
                                        style = Typography.bodySmall.copy(fontSize = 9.sp)
                                    )
                                }
                                Switch(
                                    checked = excludeSomatics,
                                    onCheckedChange = { excludeSomatics = it },
                                    colors = SwitchDefaults.colors(
                                        checkedThumbColor = Color.Black,
                                        checkedTrackColor = Color.White,
                                        uncheckedThumbColor = Color.White.copy(alpha = 0.5f),
                                        uncheckedTrackColor = Color(0xFF1F1F1F)
                                    )
                                )
                            }
                            Box(modifier = Modifier.fillMaxWidth().height(0.5.dp).background(Color.White.copy(alpha = 0.2f)))

                            // Control 2: CIE-11 Retrospective Codes
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Equivalencia Diagnóstica CIE-11 (OMS)",
                                        color = Color.White,
                                        style = Typography.bodySmall.copy(fontWeight = FontWeight.Bold, fontSize = 11.sp)
                                    )
                                    Text(
                                        text = "Inserta códigos paralelos OMS para compatibilidad global.",
                                        color = Color.White.copy(alpha = 0.5f),
                                        style = Typography.bodySmall.copy(fontSize = 9.sp)
                                    )
                                }
                                Switch(
                                    checked = cie11Enabled,
                                    onCheckedChange = { cie11Enabled = it },
                                    colors = SwitchDefaults.colors(
                                        checkedThumbColor = Color.Black,
                                        checkedTrackColor = Color.White,
                                        uncheckedThumbColor = Color.White.copy(alpha = 0.5f),
                                        uncheckedTrackColor = Color(0xFF1F1F1F)
                                    )
                                )
                            }
                            Box(modifier = Modifier.fillMaxWidth().height(0.5.dp).background(Color.White.copy(alpha = 0.2f)))

                            // Control 3: Digital Security Seal
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Sello Digital Secure-Shield",
                                        color = Color.White,
                                        style = Typography.bodySmall.copy(fontWeight = FontWeight.Bold, fontSize = 11.sp)
                                    )
                                    Text(
                                        text = "Estampa sello oficial en color azul en la firma del PDF.",
                                        color = Color.White.copy(alpha = 0.5f),
                                        style = Typography.bodySmall.copy(fontSize = 9.sp)
                                    )
                                }
                                Switch(
                                    checked = digitalStamp,
                                    onCheckedChange = { digitalStamp = it },
                                    colors = SwitchDefaults.colors(
                                        checkedThumbColor = Color.Black,
                                        checkedTrackColor = Color.White,
                                        uncheckedThumbColor = Color.White.copy(alpha = 0.5f),
                                        uncheckedTrackColor = Color(0xFF1F1F1F)
                                    )
                                )
                            }
                            Box(modifier = Modifier.fillMaxWidth().height(0.5.dp).background(Color.White.copy(alpha = 0.2f)))

                            Spacer(modifier = Modifier.height(10.dp))

                            // Control 4: Supervisor Notes Text field
                            Text(
                                text = "ANOTACIONES COMPLEMENTARIAS DEL SUPERVISOR (PRO)",
                                color = Color.White,
                                style = Typography.bodySmall.copy(fontWeight = FontWeight.Bold, fontSize = 10.sp)
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            OutlinedTextField(
                                value = supervisorNotes,
                                onValueChange = { supervisorNotes = it },
                                placeholder = {
                                    Text(
                                        "Ingrese observaciones diagnósticas complementarias para adjuntar al informe...",
                                        fontSize = 11.sp,
                                        color = Color.White.copy(alpha = 0.4f)
                                    )
                                },
                                modifier = Modifier.fillMaxWidth().height(75.dp),
                                textStyle = Typography.bodySmall.copy(color = Color.White, fontSize = 11.sp),
                                colors = OutlinedTextFieldDefaults.colors(
                                    cursorColor = Color.White,
                                    focusedBorderColor = Color.White,
                                    unfocusedBorderColor = Color.White.copy(alpha = 0.3f),
                                    focusedContainerColor = Color(0xFF0F0F0F),
                                    unfocusedContainerColor = Color(0xFF070707)
                                ),
                                maxLines = 3
                            )

                            Spacer(modifier = Modifier.height(14.dp))

                            // Real Live Crypto Audit Hash badge
                            val integrityHash = remember(result, excludeSomatics, cie11Enabled, digitalStamp, supervisorNotes) {
                                com.example.utils.ReportGenerator.calculateReportHash(result, supervisorNotes)
                            }
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(Color(0xFF111111))
                                    .border(1.dp, Color.White.copy(alpha = 0.15f))
                                    .padding(8.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Icon(
                                        imageVector = Icons.Default.Lock,
                                        contentDescription = null,
                                        tint = Color.White,
                                        modifier = Modifier.size(12.dp)
                                    )
                                    Text(
                                        text = "HASH DE AUDITORÍA INMUTABLE:",
                                        color = Color.White.copy(alpha = 0.6f),
                                        style = Typography.bodySmall.copy(fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace, fontSize = 8.sp, fontWeight = FontWeight.Bold)
                                    )
                                }
                                Text(
                                    text = integrityHash,
                                    color = Color.White,
                                    style = Typography.bodySmall.copy(fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace, fontSize = 9.sp, fontWeight = FontWeight.Black)
                                )
                            }
                        }
                    }
                }
            }

            // Export Actions
            item {
                Spacer(modifier = Modifier.height(16.dp))
                NexusPrimaryButton(
                    text = "EXPORTAR INFORME CLÍNICO PDF",
                    onClick = {
                        ReportGenerator.generateAndSharePdf(
                            context,
                            result,
                            excludeSomatics = excludeSomatics,
                            cie11Enabled = cie11Enabled,
                            digitalStamp = digitalStamp,
                            supervisorNotes = supervisorNotes
                        )
                    },
                    modifier = Modifier.fillMaxWidth()
                )
                
                Spacer(modifier = Modifier.height(10.dp))
                
                NexusPrimaryButton(
                    text = "DESCARGAR GRÁFICAS Y BAREMOS (PDF)",
                    onClick = {
                        ReportGenerator.generateAndShareBaremosPdf(
                            context,
                            result
                        )
                    },
                    modifier = Modifier.fillMaxWidth()
                )
                
                Spacer(modifier = Modifier.height(16.dp))
                
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(Color.Black)
                        .border(1.dp, Color.White.copy(alpha = 0.3f), RoundedCornerShape(12.dp))
                        .clickable { viewModel.reset() }
                        .padding(16.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "VOLVER AL INICIO DE DIAGNÓSTICOS",
                        style = Typography.labelMedium.copy(fontWeight = FontWeight.Bold, letterSpacing = 1.sp),
                        color = Color.White
                    )
                }
            }
        }
    }
}

@Composable
fun PatientDossierView(
    viewModel: TestViewModel,
    settingsViewModel: SettingsViewModel = viewModel(),
    patient: Demographics,
    onBack: () -> Unit,
    onStartNewWithDemographics: (Demographics) -> Unit
) {
    val context = LocalContext.current
    val history = viewModel.getHistoryForPatient(patient.name, patient.surname, patient.cedula)
    val scrollState = rememberScrollState()

    val locationName by settingsViewModel.locationName.collectAsState()
    val temperature by settingsViewModel.temperature.collectAsState()
    val timeFormat by settingsViewModel.timeFormat.collectAsState()

    var currentTime by remember { mutableStateOf(java.util.Calendar.getInstance()) }
    
    LaunchedEffect(Unit) {
        settingsViewModel.fetchLocationAndWeather()
        while(true) {
            currentTime = java.util.Calendar.getInstance()
            kotlinx.coroutines.delay(1000)
        }
    }

    val timeFormatter = remember(timeFormat) {
        val pattern = if (timeFormat == "12H") "hh:mm:ss a" else "HH:mm:ss"
        java.text.SimpleDateFormat(pattern, java.util.Locale.getDefault())
    }
    val dateFormatter = java.text.SimpleDateFormat("dd/MM/yyyy", java.util.Locale.getDefault())

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .verticalScroll(scrollState)
            .padding(horizontal = 24.dp, vertical = 8.dp)
    ) {
        Spacer(modifier = Modifier.height(16.dp))

        // Real-time Dashboard
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(Color(0xFF080808))
                .border(1.dp, Color.White.copy(alpha = 0.15f), RoundedCornerShape(12.dp))
                .padding(16.dp)
        ) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(text = timeFormatter.format(currentTime.time), style = Typography.headlineMedium.copy(fontWeight = FontWeight.Bold), color = Color.White)
                Text(text = dateFormatter.format(currentTime.time), style = Typography.bodyMedium, color = Color.Gray)
            }
            Spacer(modifier = Modifier.height(8.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.LocationOn, contentDescription = null, tint = Color.Gray, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text(text = locationName, style = Typography.bodySmall, color = Color.White)
                Spacer(modifier = Modifier.width(16.dp))
                Icon(Icons.Default.Cloud, contentDescription = null, tint = Color.Gray, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text(text = temperature, style = Typography.bodySmall, color = Color.White)
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        // Back Header
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = onBack,
                modifier = Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .background(Color.Black)
                    .border(1.dp, Color.White.copy(alpha = 0.25f), CircleShape)
            ) {
                Icon(
                    imageVector = Icons.Default.ArrowBack,
                    contentDescription = "Volver",
                    tint = Color.White,
                    modifier = Modifier.size(16.dp)
                )
            }
            Spacer(modifier = Modifier.width(16.dp))
            Column {
                Text(
                    text = "DOSSIER CLÍNICO INTEGRAL",
                    style = Typography.labelSmall.copy(letterSpacing = 2.sp, fontWeight = FontWeight.Bold, fontSize = 8.sp),
                    color = Color.Gray
                )
                Text(
                    text = "${patient.name} ${patient.surname} | ID: ${patient.cedula}",
                    style = Typography.headlineMedium.copy(fontSize = 18.sp, fontWeight = FontWeight.Bold),
                    color = Color.White
                )
            }
        }

        Spacer(modifier = Modifier.height(20.dp))

        // Basic Profile Metadata Cards
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Edad Box
            Box(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(12.dp))
                    .background(Color(0xFF0A0A0A))
                    .border(1.dp, Color.White.copy(alpha = 0.1f), RoundedCornerShape(12.dp))
                    .padding(12.dp)
            ) {
                Column {
                    Text("EDAD", style = Typography.labelSmall.copy(fontSize = 8.sp, color = Color.Gray))
                    Spacer(modifier = Modifier.height(4.dp))
                    Text("${patient.age} años", style = Typography.bodyMedium.copy(fontWeight = FontWeight.Bold), color = Color.White)
                }
            }

            // Sex Box
            Box(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(12.dp))
                    .background(Color(0xFF0A0A0A))
                    .border(1.dp, Color.White.copy(alpha = 0.1f), RoundedCornerShape(12.dp))
                    .padding(12.dp)
            ) {
                Column {
                    Text("BIOTIPO", style = Typography.labelSmall.copy(fontSize = 8.sp, color = Color.Gray))
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(if (patient.sex == "F") "Femenino" else "Masculino", style = Typography.bodyMedium.copy(fontWeight = FontWeight.Bold), color = Color.White)
                }
            }

            // Cédula Box
            Box(
                modifier = Modifier
                    .weight(1.5f)
                    .clip(RoundedCornerShape(12.dp))
                    .background(Color(0xFF0A0A0A))
                    .border(1.dp, Color.White.copy(alpha = 0.1f), RoundedCornerShape(12.dp))
                    .padding(12.dp)
            ) {
                Column {
                    Text("IDENTIFICACIÓN PR.", style = Typography.labelSmall.copy(fontSize = 8.sp, color = Color.Gray))
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(patient.cedula.ifBlank { "SIN CÉDULA" }, style = Typography.bodyMedium.copy(fontWeight = FontWeight.Bold, fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace, fontSize = 11.sp), color = Color.White)
                }
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        // Clinical ID Badge
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(Color(0xFF070707))
                .border(1.dp, Color.White.copy(alpha = 0.15f), RoundedCornerShape(12.dp))
                .padding(horizontal = 16.dp, vertical = 10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(imageVector = Icons.Default.Lock, contentDescription = null, tint = Color.Gray, modifier = Modifier.size(12.dp))
                    Text(
                        text = "ID CRIPTOGRÁFICO",
                        style = Typography.labelSmall.copy(fontSize = 8.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp),
                        color = Color.Gray
                    )
                }
                Text(
                    text = patient.id,
                    style = Typography.labelSmall.copy(fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace, fontWeight = FontWeight.Bold, fontSize = 8.sp),
                    color = Color.White
                )
            }
        }

        Spacer(modifier = Modifier.height(24.dp))

        // CLINICAL EVOLUTION CHART TITLE & TREND INDEX
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "TRAYECTORIA DE EVOLUCIÓN",
                style = Typography.labelSmall.copy(letterSpacing = 1.sp, color = Color.White, fontWeight = FontWeight.Bold),
            )
            
            // Calculate trend badge
            if (history.size >= 2) {
                val fScore = viewModel.getScorePercent(history.first())
                val lScore = viewModel.getScorePercent(history.last())
                val diff = lScore - fScore
                val (trendText, trendColor) = when {
                    diff < -10 -> "SINTOMATOLOGÍA EN DESCENSO" to Color.White
                    diff > 10 -> "SINTOMATOLOGÍA EN ASCENSO" to Color(0xFF999999)
                    else -> "ESTADO CLÍNICO ESTABLE" to Color(0xFF666666)
                }
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(4.dp))
                        .background(trendColor.copy(alpha = 0.15f))
                        .border(1.dp, trendColor.copy(alpha = 0.4f), RoundedCornerShape(4.dp))
                        .padding(horizontal = 6.dp, vertical = 2.dp)
                ) {
                    Text(
                        text = trendText,
                        style = Typography.labelSmall.copy(fontSize = 7.sp, fontWeight = FontWeight.Bold, color = trendColor),
                    )
                }
            } else {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(4.dp))
                        .background(Color.White.copy(alpha = 0.1f))
                        .padding(horizontal = 6.dp, vertical = 2.dp)
                ) {
                    Text(
                        text = "CONTROL INICIAL BASAL",
                        style = Typography.labelSmall.copy(fontSize = 7.sp, fontWeight = FontWeight.Bold, color = Color.Gray),
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        // Graph Section
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(120.dp)
                .clip(RoundedCornerShape(16.dp))
                .border(1.dp, Color.White.copy(alpha = 0.15f), RoundedCornerShape(16.dp))
                .background(Color(0xFF050505))
        ) {
            if (history.size >= 2) {
                Canvas(modifier = Modifier.fillMaxSize().padding(horizontal = 24.dp, vertical = 20.dp)) {
                    val width = size.width
                    val height = size.height

                    // Draw grids
                    val gridColor = Color.White.copy(alpha = 0.08f)
                    val strokeW = 1.dp.toPx()
                    val horLines = 3
                    for (i in 1..horLines) {
                        val y = (height / (horLines + 1)) * i
                        drawLine(gridColor, Offset(0f, y), Offset(width, y), strokeW)
                    }

                    // Extract coordinates
                    val scores = history.map { viewModel.getScorePercent(it) }
                    val maxVal = 100f
                    val stepX = width / (history.size - 1)

                    val path = androidx.compose.ui.graphics.Path()
                    val dataPointsList = mutableListOf<androidx.compose.ui.geometry.Offset>()
                    scores.forEachIndexed { idx, score ->
                        val x = idx * stepX
                        val y = height - ((score.toFloat() / maxVal) * height)
                        dataPointsList.add(androidx.compose.ui.geometry.Offset(x, y))
                        if (idx == 0) {
                            path.moveTo(x, y)
                        } else {
                            path.lineTo(x, y)
                        }
                    }

                    // Stroke Path
                    drawPath(
                        path = path,
                        color = Color.White,
                        style = androidx.compose.ui.graphics.drawscope.Stroke(width = 2.dp.toPx(), cap = androidx.compose.ui.graphics.StrokeCap.Round)
                    )

                    // Draw points & annotations
                    dataPointsList.forEachIndexed { idx, point ->
                        drawCircle(Color.White, radius = 4.dp.toPx(), center = point)
                        drawCircle(Color.Black, radius = 2.dp.toPx(), center = point)
                    }

                    // Gradient fill underneath path
                    val fillPath = androidx.compose.ui.graphics.Path().apply {
                        addPath(path)
                        lineTo(width, height)
                        lineTo(0f, height)
                        close()
                    }
                    drawPath(
                        path = fillPath,
                        brush = androidx.compose.ui.graphics.Brush.verticalGradient(
                            listOf(Color.White.copy(alpha = 0.12f), Color.Transparent)
                        )
                    )
                }
            } else {
                // Empty state for 1 result
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Icon(imageVector = Icons.Default.ShowChart, contentDescription = null, tint = Color.White.copy(alpha = 0.2f), modifier = Modifier.size(36.dp))
                        Text(
                            text = "Se requieren múltiples sesiones para trazar la trayectoria",
                            style = Typography.labelSmall.copy(color = Color.Gray),
                            textAlign = androidx.compose.ui.text.style.TextAlign.Center
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(24.dp))

        // EVALUATIONS TIMELINE LIST
        Text(
            text = "CRONOLOGÍA DE EVALUACIONES",
            style = Typography.labelSmall.copy(letterSpacing = 1.sp, color = Color.White, fontWeight = FontWeight.Bold),
        )
        Spacer(modifier = Modifier.height(12.dp))

        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            history.reversed().forEachIndexed { index, res ->
                val severityVal = viewModel.getScorePercent(res)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(Color(0xFF070707))
                        .border(1.dp, Color.White.copy(alpha = 0.12f), RoundedCornerShape(12.dp))
                        .padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // Left timeline step dot
                    Box(
                        modifier = Modifier
                            .size(10.dp)
                            .clip(CircleShape)
                            .background(if (index == 0) Color.White else Color.White.copy(alpha = 0.3f))
                    )
                    Spacer(modifier = Modifier.width(14.dp))
                    
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = res.testName,
                            style = Typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                            color = Color.White
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = formatTestResultDate(res.timestamp, timeFormat),
                            style = Typography.labelSmall.copy(fontSize = 10.sp),
                            color = Color.Gray
                        )
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        // Severity badge
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .background(Color.Black)
                                .border(1.dp, Color.White.copy(alpha = 0.2f), RoundedCornerShape(6.dp))
                                .padding(horizontal = 8.dp, vertical = 4.dp)
                        ) {
                            Text(
                                text = "$severityVal%",
                                style = Typography.labelSmall.copy(fontSize = 9.sp, fontWeight = FontWeight.Bold, fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace),
                                color = Color.White
                            )
                        }

                        // Open Report Button
                        IconButton(
                            onClick = { viewModel.viewSavedResult(res) },
                            modifier = Modifier
                                .size(28.dp)
                                .clip(CircleShape)
                                .background(Color.Black)
                                .border(1.dp, Color.White.copy(alpha = 0.25f), CircleShape)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Description,
                                contentDescription = "Ver Diagnóstico",
                                tint = Color.White,
                                modifier = Modifier.size(12.dp)
                            )
                        }

                        // Delete evaluation
                        IconButton(
                            onClick = { viewModel.deleteResult(res) },
                            modifier = Modifier
                                .size(28.dp)
                                .clip(CircleShape)
                                .background(Color.Black)
                                .border(1.dp, Color.White.copy(alpha = 0.25f), CircleShape)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Delete,
                                contentDescription = "Eliminar Registro",
                                tint = Color.White,
                                modifier = Modifier.size(12.dp)
                            )
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(24.dp))

        // CLINICAL TREND EVALUATION DASHBOARD (Structured Executive Clinical Report)
        val evoLang = com.example.ui.i18n.LocalNexusStrings.current.langCode
        Text(
            text = com.example.ui.i18n.tr(evoLang, "ANÁLISIS DE EVOLUCIÓN HISTÓRICO-CLÍNICA", "HISTORICAL CLINICAL EVOLUTION ANALYSIS", "KLINISCHE VERLAUFSANALYSE", "ANALYSE D'ÉVOLUTION CLINIQUE", "ANÁLISE DE EVOLUÇÃO CLÍNICA", "ANALISI EVOLUZIONE CLINICA"),
            style = Typography.labelSmall.copy(letterSpacing = 1.2.sp, color = Color.White, fontWeight = FontWeight.Bold),
        )
        Spacer(modifier = Modifier.height(12.dp))

        val firstScore = if (history.isNotEmpty()) viewModel.getScorePercent(history.first()) else 0
        val lastScore = if (history.isNotEmpty()) viewModel.getScorePercent(history.last()) else 0
        val delta = lastScore - firstScore
        val trendLabel = when {
            history.size < 2 -> "Evaluación basal"
            delta < -10 -> "Mejoría (${delta}%)"
            delta > 10 -> "Alerta (+${delta}%)"
            else -> "Estable (${if (delta >= 0) "+$delta" else "$delta"}%)"
        }
        val severityLabel = when {
            lastScore > 65 -> "Severidad alta"
            lastScore > 35 -> "Severidad moderada"
            else -> "Rango adaptativo / leve"
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .border(1.dp, Color(0xFF262629), RoundedCornerShape(16.dp))
                .background(Color(0xFF0E0E10))
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Cabecera clínica ejecutiva
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "${patient.name} ${patient.surname}".trim(),
                        color = Color.White,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Expediente · Cédula ${patient.cedula.ifBlank { "No registrada" }}",
                        color = TextSecondary,
                        fontSize = 12.sp
                    )
                }
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(Color(0xFF1D1D20))
                        .border(1.dp, Color(0xFF333338), RoundedCornerShape(8.dp))
                        .padding(horizontal = 10.dp, vertical = 5.dp)
                ) {
                    Text(
                        text = trendLabel,
                        color = Color.White,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }

            // Indicadores clave (KPIs)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf(
                    "Sesiones" to "${history.size}",
                    "Severidad actual" to "$lastScore%",
                    "Estado clínico" to severityLabel
                ).forEach { (k, v) ->
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(12.dp))
                            .background(Color(0xFF161619))
                            .border(1.dp, Color(0xFF242428), RoundedCornerShape(12.dp))
                            .padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Text(k, color = TextSecondary, fontSize = 10.sp)
                        Text(v, color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                    }
                }
            }

            HorizontalDivider(color = Color(0xFF222226))

            // Línea de tiempo estructurada por sesión
            Text(
                text = "REGISTRO LONGITUDINAL DE SESIONES",
                color = TextSecondary,
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.sp
            )

            val sessionFmt = remember { java.text.SimpleDateFormat("dd/MM/yyyy · HH:mm", java.util.Locale.getDefault()) }
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                history.forEachIndexed { idx, res ->
                    val sScore = viewModel.getScorePercent(res)
                    val sStage = when {
                        sScore > 65 -> "Severidad grave"
                        sScore > 35 -> "Severidad moderada"
                        else -> "Rango leve / adaptativo"
                    }
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(Color(0xFF141417))
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Sesión #${idx + 1} · ${res.testName}",
                                color = Color.White,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.weight(1f)
                            )
                            Text(
                                text = "$sScore%",
                                color = Color.White,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        LinearProgressIndicator(
                            progress = { (sScore / 100f).coerceIn(0f, 1f) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(5.dp)
                                .clip(RoundedCornerShape(4.dp)),
                            color = Color.White,
                            trackColor = Color(0xFF2A2A2E)
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(sStage, color = TextSecondary, fontSize = 11.sp)
                            Text(sessionFmt.format(java.util.Date(res.timestamp)), color = TextTertiary, fontSize = 11.sp)
                        }
                    }
                }
            }

            HorizontalDivider(color = Color(0xFF222226))

            // Síntesis clínica interpretativa (sin líneas ASCII ni monoespaciado)
            Text(
                text = "SÍNTESIS CLÍNICA INTERPRETATIVA",
                color = TextSecondary,
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.sp
            )
            val narrativeSummary = when {
                history.size < 2 ->
                    "Se ha establecido la línea base psicométrica del paciente ($lastScore% · $severityLabel). Se recomienda realizar un control de seguimiento en 2 a 4 semanas para evaluar evolución sintomática y respuesta a la intervención."
                delta < -10 ->
                    "Se evidencia una reducción clínica significativa de ${-delta}% respecto a la línea base ($firstScore% → $lastScore%), compatible con respuesta favorable al plan terapéutico y mayor regulación emocional. Sugerencia: consolidar estrategias de prevención de recaídas."
                delta > 10 ->
                    "Se registra un incremento sintomático de +$delta% ($firstScore% → $lastScore%), indicando posible presencia de nuevos estresores o necesidad de reajustar el abordaje clínico. Sugerencia: revisar adherencia, red de apoyo y factores precipitantes."
                else ->
                    "La trayectoria se mantiene estable entre la evaluación inicial ($firstScore%) y el control actual ($lastScore%), con carga clínica en $severityLabel. Sugerencia: sostener seguimiento estructurado y objetivos terapéuticos focalizados."
            }
            Text(
                text = narrativeSummary,
                color = Color(0xFFE5E5EA),
                fontSize = 13.sp,
                lineHeight = 20.sp
            )
        }

        Spacer(modifier = Modifier.height(28.dp))

        // ACTION BUTTON: PRE-POPULATE DEMOGRAPHICS TO FORM AND SWITCH
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(Color.White)
                .clickable { onStartNewWithDemographics(patient) }
                .padding(vertical = 14.dp),
            contentAlignment = Alignment.Center
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(
                    imageVector = Icons.Default.Assignment,
                    contentDescription = null,
                    tint = Color.Black,
                    modifier = Modifier.size(18.dp)
                )
                val btnLang = com.example.ui.i18n.LocalNexusStrings.current.langCode
                Text(
                    text = com.example.ui.i18n.tr(btnLang, "INICIAR EVALUACIÓN DE SEGUIMIENTO", "START FOLLOW-UP EVALUATION", "FOLGEBEWERTUNG STARTEN", "DÉMARRER LE SUIVI", "INICIAR AVALIAÇÃO DE SEGUIMENTO", "AVVIA VALUTAZIONE DI FOLLOW-UP"),
                    style = Typography.labelMedium.copy(fontWeight = FontWeight.Bold, color = Color.Black, letterSpacing = 1.sp),
                )
            }
        }
        Spacer(modifier = Modifier.height(24.dp))
    }
}
