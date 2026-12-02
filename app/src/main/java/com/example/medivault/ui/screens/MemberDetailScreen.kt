package com.example.medivault.ui.screens

import android.net.Uri
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import com.example.medivault.data.database.Member
import com.example.medivault.data.database.Medication
import com.example.medivault.data.database.Reminder
import com.example.medivault.data.database.HealthMetric
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.foundation.Canvas
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.medivault.ui.viewmodel.HealthViewModel
import java.io.File
import java.time.LocalDate

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MemberDetailScreen(
    viewModel: HealthViewModel,
    memberId: Long,
    onBackClick: () -> Unit
) {
    val context = LocalContext.current
    
    // Select the current member in ViewModel
    LaunchedEffect(memberId) {
        viewModel.selectMember(memberId)
    }

    val member by viewModel.selectedMember.collectAsState()
    val prescriptions by viewModel.selectedMemberPrescriptions.collectAsState()
    val medications by viewModel.selectedMemberMedications.collectAsState()
    val metrics by viewModel.selectedMemberHealthMetrics.collectAsState()
    val reminders by viewModel.selectedMemberReminders.collectAsState()
    val interactionWarning by viewModel.interactionWarning.collectAsState()

    var showAddMedDialog by remember { mutableStateOf(false) }
    var tempPhotoUri by remember { mutableStateOf<Uri?>(null) }
    var tempPhotoFile by remember { mutableStateOf<File?>(null) }

    // Launcher for taking a picture
    val takePictureLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture()
    ) { success ->
        if (success && tempPhotoFile != null) {
            viewModel.addPrescription(
                imagePath = tempPhotoFile!!.absolutePath,
                date = LocalDate.now().toString(),
                notes = "Đơn thuốc ngày ${LocalDate.now()}"
            )
        }
    }

    val isDark by viewModel.isDarkMode.collectAsState()
    val gradientColors = if (isDark) {
        listOf(Color(0xFF0F172A), Color(0xFF1E293B), Color(0xFF0F172A))
    } else {
        listOf(Color(0xFFF0F4F8), Color(0xFFE6EFFD), Color(0xFFF0F4F8))
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(member?.name ?: "Chi tiết thành viên", fontWeight = FontWeight.Bold, color = Color.White) },
                navigationIcon = {
                    IconButton(onClick = onBackClick) {
                        Icon(Icons.Default.ArrowBack, contentDescription = "Quay lại", tint = Color.White)
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = Color(0xFF00695C)
                ),
                actions = {
                    IconButton(onClick = { viewModel.toggleTheme() }) {
                        Icon(
                            imageVector = if (isDark) Icons.Default.LightMode else Icons.Default.DarkMode,
                            contentDescription = "Đổi Theme",
                            tint = Color.White
                        )
                    }
                    member?.let { mbr ->
                        IconButton(onClick = {
                            val file = viewModel.exportMemberPdfReport(context, mbr, medications, metrics)
                            if (file != null) {
                                android.widget.Toast.makeText(context, "Đã xuất PDF báo cáo tại: ${file.absolutePath}", android.widget.Toast.LENGTH_LONG).show()
                            } else {
                                android.widget.Toast.makeText(context, "Lỗi xuất báo cáo PDF", android.widget.Toast.LENGTH_SHORT).show()
                            }
                        }) {
                            Icon(Icons.Default.PictureAsPdf, contentDescription = "Xuất PDF", tint = Color.White)
                        }
                        IconButton(onClick = {
                            viewModel.deleteMember(mbr)
                            onBackClick()
                        }) {
                            Icon(Icons.Default.Delete, contentDescription = "Xóa hồ sơ", tint = Color.White)
                        }
                    }
                }
            )
        }
    ) { paddingValues ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .background(Brush.verticalGradient(colors = gradientColors))
        ) {
            if (member == null) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }
            } else {
                val diseaseList = remember(member!!.underlyingDiseases) {
                    member!!.underlyingDiseases.split(",").map { it.trim() }.filter { it.isNotBlank() }
                }

                // Keep track of which diseases are expanded
                val expandedDiseases = remember { mutableStateMapOf<String, Boolean>() }
                var showAddMedDialogForDisease by remember { mutableStateOf<String?>(null) }
                var previewImageUri by remember { mutableStateOf<String?>(null) }
                var showSetReminderForMed by remember { mutableStateOf<Medication?>(null) }
                var selectedTab by remember { mutableStateOf(0) }
                var showAddMetricDialog by remember { mutableStateOf(false) }
                var selectedChartType by remember { mutableStateOf("Huyết áp") }

                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    // Interaction Warning Banner
                    interactionWarning?.let { warning ->
                        if (warning.isNotBlank()) {
                            item {
                                Card(
                                    modifier = Modifier.fillMaxWidth(),
                                    colors = CardDefaults.cardColors(containerColor = Color(0xFFFFF9C4)), // Light Yellow
                                    shape = RoundedCornerShape(12.dp),
                                    elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
                                ) {
                                    Column(modifier = Modifier.padding(16.dp)) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Icon(
                                                imageVector = Icons.Default.Warning,
                                                contentDescription = null,
                                                tint = Color(0xFFF57F17),
                                                modifier = Modifier.size(24.dp)
                                            )
                                            Spacer(modifier = Modifier.width(8.dp))
                                            Text(
                                                text = "Cảnh báo tương tác thuốc bằng AI",
                                                fontWeight = FontWeight.Bold,
                                                color = Color(0xFFF57F17),
                                                style = MaterialTheme.typography.titleMedium
                                            )
                                        }
                                        Spacer(modifier = Modifier.height(8.dp))
                                        Text(text = warning, style = MaterialTheme.typography.bodyMedium, color = Color.DarkGray)
                                    }
                                }
                            }
                        }
                    }

                    // Profile Information Card
                    item {
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.9f)),
                            elevation = CardDefaults.cardElevation(defaultElevation = 4.dp),
                            shape = RoundedCornerShape(20.dp)
                        ) {
                            Column(modifier = Modifier.padding(20.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        imageVector = Icons.Default.Person,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(32.dp)
                                    )
                                    Spacer(modifier = Modifier.width(12.dp))
                                    Text(
                                        text = "Thông tin cá nhân",
                                        style = MaterialTheme.typography.titleLarge,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer
                                    )
                                }
                                Divider(modifier = Modifier.padding(vertical = 12.dp), color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.1f))
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text("Tuổi: ", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.bodyMedium)
                                        Text("${member!!.age} tuổi", style = MaterialTheme.typography.bodyLarge)
                                    }
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text("Giới tính: ", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.bodyMedium)
                                        Text(member!!.gender, style = MaterialTheme.typography.bodyLarge)
                                    }
                                }
                                Spacer(modifier = Modifier.height(12.dp))
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text("Chiều cao: ", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.bodyMedium)
                                        Text(member!!.height.ifBlank { "Chưa cập nhật" }, style = MaterialTheme.typography.bodyLarge)
                                    }
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text("Cân nặng: ", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.bodyMedium)
                                        Text(member!!.weight.ifBlank { "Chưa cập nhật" }, style = MaterialTheme.typography.bodyLarge)
                                    }
                                }
                                if (member!!.allergies.isNotBlank()) {
                                    Spacer(modifier = Modifier.height(12.dp))
                                    Text("Dị ứng: ", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.bodyMedium, color = Color(0xFFC62828))
                                    Text(member!!.allergies, color = Color(0xFFC62828), style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold)
                                }
                            }
                        }
                    }

                    item {
                        TabRow(
                            selectedTabIndex = selectedTab,
                            containerColor = Color.Transparent,
                            contentColor = if (isDark) Color.White else Color(0xFF004D40)
                        ) {
                            Tab(
                                selected = selectedTab == 0,
                                onClick = { selectedTab = 0 },
                                text = { Text("Thuốc điều trị", fontWeight = FontWeight.Bold) }
                            )
                            Tab(
                                selected = selectedTab == 1,
                                onClick = { selectedTab = 1 },
                                text = { Text("Chỉ số sức khỏe", fontWeight = FontWeight.Bold) }
                            )
                        }
                    }

                    if (selectedTab == 0) {
                        // Underlying Diseases accordion section
                        item {
                            Text(
                                text = "Danh sách bệnh lý & Thuốc điều trị",
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(vertical = 8.dp),
                                color = if (isDark) Color.White else Color(0xFF004D40)
                            )
                        }

                        if (diseaseList.isEmpty()) {
                            item {
                                Card(
                                    modifier = Modifier.fillMaxWidth(),
                                    shape = RoundedCornerShape(16.dp),
                                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.8f))
                                ) {
                                    Box(modifier = Modifier.padding(24.dp), contentAlignment = Alignment.Center) {
                                        Text("Chưa khai báo bệnh lý nào cho thành viên này.", textAlign = TextAlign.Center, color = Color.Gray)
                                    }
                                }
                            }
                        } else {
                            items(diseaseList) { disease ->
                                val isExpanded = expandedDiseases[disease] ?: false
                                val meds = medications.filter { it.disease.trim().equals(disease, ignoreCase = true) }

                                Card(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { expandedDiseases[disease] = !isExpanded },
                                    shape = RoundedCornerShape(16.dp),
                                    elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                                    colors = CardDefaults.cardColors(
                                        containerColor = if (isExpanded) MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.9f) else MaterialTheme.colorScheme.surface.copy(alpha = 0.9f)
                                    )
                                ) {
                                    Column(modifier = Modifier.padding(16.dp)) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                                                Icon(
                                                    imageVector = Icons.Default.MedicalServices,
                                                    contentDescription = null,
                                                    tint = Color(0xFF00796B),
                                                    modifier = Modifier.size(24.dp)
                                                )
                                                Spacer(modifier = Modifier.width(8.dp))
                                                Text(
                                                    text = disease,
                                                    fontWeight = FontWeight.Bold,
                                                    style = MaterialTheme.typography.titleMedium,
                                                    color = if (isDark) Color.White else Color(0xFF004D40)
                                                )
                                            }
                                            Row(verticalAlignment = Alignment.CenterVertically) {
                                                SuggestionChip(
                                                    onClick = { expandedDiseases[disease] = !isExpanded },
                                                    label = { Text("${meds.size} thuốc") }
                                                )
                                                Spacer(modifier = Modifier.width(4.dp))
                                                Icon(
                                                    imageVector = if (isExpanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                                                    contentDescription = null
                                                )
                                            }
                                        }

                                        if (isExpanded) {
                                            Divider(modifier = Modifier.padding(vertical = 12.dp))
                                            
                                            if (meds.isEmpty()) {
                                                Text(
                                                    text = "Chưa có thuốc nào đăng ký điều trị bệnh này.",
                                                    style = MaterialTheme.typography.bodyMedium,
                                                    color = Color.Gray,
                                                    modifier = Modifier.padding(bottom = 12.dp)
                                                )
                                            } else {
                                                meds.forEach { med ->
                                                    val medReminders = reminders.filter { it.medicationId == med.id }
                                                    MedicationItemRow(
                                                        med = med,
                                                        medReminders = medReminders,
                                                        onDelete = { viewModel.deleteMedication(med) },
                                                        onImageClick = { path -> previewImageUri = path },
                                                        onAddReminderClick = { showSetReminderForMed = med }
                                                    )
                                                    Spacer(modifier = Modifier.height(8.dp))
                                                }
                                            }

                                            Button(
                                                onClick = { showAddMedDialogForDisease = disease },
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .padding(top = 8.dp),
                                                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF00796B)),
                                                shape = RoundedCornerShape(12.dp)
                                            ) {
                                                Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                                                Spacer(modifier = Modifier.width(8.dp))
                                                Text("Thêm thuốc điều trị $disease")
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        // Other medications uncategorized
                        val otherMeds = medications.filter { med ->
                            diseaseList.none { disease -> med.disease.trim().equals(disease, ignoreCase = true) }
                        }
                        if (otherMeds.isNotEmpty()) {
                            item {
                                Text(
                                    text = "Thuốc khác / Chưa phân loại",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = if (isDark) Color.White else Color(0xFF004D40),
                                    modifier = Modifier.padding(top = 8.dp)
                                )
                            }
                            items(otherMeds) { med ->
                                Card(
                                    modifier = Modifier.fillMaxWidth(),
                                    shape = RoundedCornerShape(16.dp),
                                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.9f))
                                ) {
                                    Box(modifier = Modifier.padding(16.dp)) {
                                        val medReminders = reminders.filter { it.medicationId == med.id }
                                        MedicationItemRow(
                                            med = med,
                                            medReminders = medReminders,
                                            onDelete = { viewModel.deleteMedication(med) },
                                            onImageClick = { path -> previewImageUri = path },
                                            onAddReminderClick = { showSetReminderForMed = med }
                                        )
                                    }
                                }
                            }
                        }

                        // Prescriptions images section
                        item {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Ảnh đơn thuốc",
                                    style = MaterialTheme.typography.titleLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = if (isDark) Color.White else Color(0xFF004D40)
                                )
                                IconButton(
                                    onClick = {
                                        val directory = File(context.filesDir, "prescriptions").apply { mkdirs() }
                                        val file = File(directory, "pres_${System.currentTimeMillis()}.jpg")
                                        tempPhotoFile = file
                                        val authority = "${context.packageName}.fileprovider"
                                        try {
                                            val uri = androidx.core.content.FileProvider.getUriForFile(context, authority, file)
                                            tempPhotoUri = uri
                                            takePictureLauncher.launch(uri)
                                        } catch (e: Exception) {
                                            viewModel.addPrescription(
                                                imagePath = file.absolutePath,
                                                date = LocalDate.now().toString(),
                                                notes = "Đơn thuốc mẫu (Simulated)"
                                            )
                                        }
                                    }
                                ) {
                                    Icon(Icons.Default.CameraAlt, contentDescription = "Chụp đơn thuốc", tint = Color(0xFF00796B))
                                }
                            }
                        }

                        if (prescriptions.isEmpty()) {
                            item {
                                Text("Chưa có đơn thuốc nào được lưu", style = MaterialTheme.typography.bodyMedium, color = Color.Gray)
                            }
                        } else {
                            items(prescriptions) { prescription ->
                                Card(
                                    modifier = Modifier.fillMaxWidth(),
                                    shape = RoundedCornerShape(16.dp),
                                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.9f))
                                ) {
                                    Column(modifier = Modifier.padding(16.dp)) {
                                        Text("Ngày chụp: ${prescription.date}", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.bodyMedium)
                                        Spacer(modifier = Modifier.height(8.dp))
                                        AsyncImage(
                                            model = prescription.imagePath,
                                            contentDescription = prescription.notes,
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(200.dp)
                                                .clip(RoundedCornerShape(12.dp))
                                                .clickable { previewImageUri = prescription.imagePath },
                                            contentScale = ContentScale.Crop
                                        )
                                        Spacer(modifier = Modifier.height(12.dp))
                                        val isOcrProcessing by viewModel.isOcrProcessing.collectAsState()
                                        Button(
                                            onClick = {
                                                val bitmap = BitmapFactory.decodeFile(prescription.imagePath)
                                                if (bitmap != null) {
                                                    viewModel.extractPrescriptionMedicines(bitmap, member!!.id)
                                                } else {
                                                    android.widget.Toast.makeText(context, "Không thể đọc tệp ảnh", android.widget.Toast.LENGTH_SHORT).show()
                                                }
                                            },
                                            modifier = Modifier.fillMaxWidth(),
                                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF00796B)),
                                            shape = RoundedCornerShape(12.dp),
                                            enabled = !isOcrProcessing
                                        ) {
                                            if (isOcrProcessing) {
                                                CircularProgressIndicator(modifier = Modifier.size(20.dp), color = Color.White)
                                            } else {
                                                Icon(Icons.Default.Medication, contentDescription = null, modifier = Modifier.size(16.dp))
                                                Spacer(modifier = Modifier.width(8.dp))
                                                Text("Phân tích đơn thuốc bằng AI")
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    } else {
                        // Health metrics tab
                        item {
                            val filteredMetrics = metrics.filter { it.type == selectedChartType }
                            Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    listOf("Huyết áp", "Đường huyết", "Cân nặng").forEach { type ->
                                        FilterChip(
                                            selected = selectedChartType == type,
                                            onClick = { selectedChartType = type },
                                            label = { Text(type) }
                                        )
                                    }
                                }

                                // Draw Canvas Chart
                                HealthMetricChart(metrics = filteredMetrics)

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text("Lịch sử ghi nhận ($selectedChartType)", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
                                    Button(
                                        onClick = { showAddMetricDialog = true },
                                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF00796B))
                                    ) {
                                        Text("Thêm chỉ số")
                                    }
                                }

                                if (filteredMetrics.isEmpty()) {
                                    Text("Chưa có chỉ số nào được ghi lại", style = MaterialTheme.typography.bodyMedium, color = Color.Gray)
                                } else {
                                    filteredMetrics.forEach { metric ->
                                        Card(
                                            modifier = Modifier.fillMaxWidth(),
                                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.9f))
                                        ) {
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .padding(16.dp),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Column {
                                                    val displayValue = if (metric.type == "Huyết áp" && metric.valueSecondary != null) {
                                                        "${metric.value.toInt()}/${metric.valueSecondary.toInt()} mmHg"
                                                    } else if (metric.type == "Đường huyết") {
                                                        "${metric.value} mg/dL"
                                                    } else {
                                                        "${metric.value} kg"
                                                    }
                                                    Text(displayValue, fontWeight = FontWeight.Bold, fontSize = 20.sp, color = Color(0xFF00796B))
                                                    Text("Ngày: ${metric.date} | ${metric.notes}", style = MaterialTheme.typography.bodySmall, color = Color.Gray)
                                                }
                                                IconButton(onClick = { viewModel.deleteHealthMetric(metric) }) {
                                                    Icon(Icons.Default.Delete, contentDescription = "Xóa chỉ số", tint = Color(0xFFC62828))
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // Add medication dialog for a specific disease
                if (showAddMedDialogForDisease != null) {
                    AddMedicationDialog(
                        prefilledDisease = showAddMedDialogForDisease!!,
                        onDismiss = { showAddMedDialogForDisease = null },
                        onConfirm = { name, dosage, freq, disease, imagePath ->
                            viewModel.addMedication(name, dosage, freq, disease, imagePath)
                            showAddMedDialogForDisease = null
                        }
                    )
                }

                // Configure reminder dialog for a medication
                if (showSetReminderForMed != null) {
                    ConfigureReminderDialog(
                        medicationName = showSetReminderForMed!!.name,
                        onDismiss = { showSetReminderForMed = null },
                        onConfirm = { time, daysList ->
                            viewModel.addReminder(
                                showSetReminderForMed!!,
                                time,
                                daysList.joinToString(","),
                                member!!.name
                            )
                            showSetReminderForMed = null
                        }
                    )
                }

                // Preview Image dialog
                if (previewImageUri != null) {
                    AlertDialog(
                        onDismissRequest = { previewImageUri = null },
                        title = null,
                        text = {
                            Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                                AsyncImage(
                                    model = previewImageUri,
                                    contentDescription = "Xem ảnh",
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(12.dp))
                                )
                            }
                        },
                        confirmButton = {
                            TextButton(onClick = { previewImageUri = null }) {
                                Text("Đóng")
                            }
                        }
                    )
                }

                if (showAddMetricDialog) {
                    AddHealthMetricDialog(
                        onDismiss = { showAddMetricDialog = false },
                        onConfirm = { type, value, valueSec, notes ->
                            viewModel.addHealthMetric(type, value, valueSec, notes)
                            showAddMetricDialog = false
                        }
                    )
                }
            }
        }
    }
}

@Composable
fun MedicationItemRow(
    med: Medication,
    medReminders: List<Reminder>,
    onDelete: () -> Unit,
    onImageClick: (String) -> Unit,
    onAddReminderClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surface, shape = RoundedCornerShape(12.dp))
            .padding(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (!med.imagePath.isNullOrBlank()) {
            AsyncImage(
                model = med.imagePath,
                contentDescription = med.name,
                modifier = Modifier
                    .size(50.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .clickable { onImageClick(med.imagePath) },
                contentScale = ContentScale.Crop
            )
            Spacer(modifier = Modifier.width(12.dp))
        } else {
            Box(
                modifier = Modifier
                    .size(50.dp)
                    .background(Color(0xFF00796B).copy(alpha = 0.1f), shape = RoundedCornerShape(8.dp)),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Default.Medication, contentDescription = null, tint = Color(0xFF00796B))
            }
            Spacer(modifier = Modifier.width(12.dp))
        }

        Column(modifier = Modifier.weight(1f)) {
            Text(med.name, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.bodyLarge)
            Text("Liều: ${med.dosage} | Tần suất: ${med.frequency}", style = MaterialTheme.typography.bodyMedium, color = Color.Gray)
            Text("Bắt đầu: ${med.dateAdded}", style = MaterialTheme.typography.bodySmall, color = Color.LightGray)

            if (medReminders.isNotEmpty()) {
                val dayMapping = mapOf(
                    "2" to "T2", "3" to "T3", "4" to "T4", "5" to "T5", "6" to "T6", "7" to "T7", "8" to "CN"
                )
                Spacer(modifier = Modifier.height(4.dp))
                medReminders.forEach { rem ->
                    val days = rem.daysOfWeek.split(",").mapNotNull { dayMapping[it.trim()] }.joinToString(",")
                    Text("🔔 Lịch: ${rem.time} ($days)", style = MaterialTheme.typography.bodySmall, color = Color(0xFF00796B), fontWeight = FontWeight.Bold)
                }
            }
        }

        IconButton(onClick = onAddReminderClick) {
            Icon(Icons.Default.Alarm, contentDescription = "Cài nhắc nhở", tint = Color(0xFF00796B))
        }

        IconButton(onClick = onDelete) {
            Icon(Icons.Default.Delete, contentDescription = "Xóa thuốc", tint = Color(0xFFC62828))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ConfigureReminderDialog(
    medicationName: String,
    onDismiss: () -> Unit,
    onConfirm: (String, List<String>) -> Unit
) {
    var hour by remember { mutableStateOf("08") }
    var minute by remember { mutableStateOf("00") }
    val days = listOf("2", "3", "4", "5", "6", "7", "8")
    val dayMapping = mapOf(
        "2" to "Thứ 2", "3" to "Thứ 3", "4" to "Thứ 4", "5" to "Thứ 5", "6" to "Thứ 6", "7" to "Thứ 7", "8" to "Chủ nhật"
    )
    val selectedDays = remember { mutableStateListOf("2", "3", "4", "5", "6", "7", "8") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Đặt lịch nhắc nhở: $medicationName", fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("Chọn thời gian:", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.bodyMedium)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = hour,
                        onValueChange = { if (it.length <= 2) hour = it },
                        label = { Text("Giờ") },
                        modifier = Modifier.weight(1f)
                    )
                    Text(":", fontWeight = FontWeight.Bold, fontSize = 24.sp)
                    OutlinedTextField(
                        value = minute,
                        onValueChange = { if (it.length <= 2) minute = it },
                        label = { Text("Phút") },
                        modifier = Modifier.weight(1f)
                    )
                }

                Spacer(modifier = Modifier.height(4.dp))
                Text("Lặp lại các ngày:", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.bodyMedium)
                
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    days.forEach { day ->
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    if (selectedDays.contains(day)) {
                                        selectedDays.remove(day)
                                    } else {
                                        selectedDays.add(day)
                                    }
                                }
                        ) {
                            Checkbox(
                                checked = selectedDays.contains(day),
                                onCheckedChange = {
                                    if (selectedDays.contains(day)) {
                                        selectedDays.remove(day)
                                    } else {
                                        selectedDays.add(day)
                                    }
                                }
                            )
                            Text(dayMapping[day] ?: "", modifier = Modifier.padding(start = 8.dp))
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val finalHour = hour.padStart(2, '0')
                    val finalMinute = minute.padStart(2, '0')
                    onConfirm("$finalHour:$finalMinute", selectedDays.toList())
                },
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF00796B))
            ) {
                Text("Lưu")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Hủy")
            }
        }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddMedicationDialog(
    prefilledDisease: String,
    onDismiss: () -> Unit,
    onConfirm: (String, String, String, String, String?) -> Unit
) {
    val context = LocalContext.current
    var name by remember { mutableStateOf("") }
    var dosage by remember { mutableStateOf("") }
    var frequency by remember { mutableStateOf("") }
    
    var capturedImagePath by remember { mutableStateOf<String?>(null) }
    var tempPhotoFile by remember { mutableStateOf<File?>(null) }

    val takePictureLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture()
    ) { success ->
        if (success && tempPhotoFile != null) {
            capturedImagePath = tempPhotoFile!!.absolutePath
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Thêm thuốc điều trị: $prefilledDisease", fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Tên thuốc") },
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = dosage,
                    onValueChange = { dosage = it },
                    label = { Text("Liều dùng (ví dụ: 1 viên)") },
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = frequency,
                    onValueChange = { frequency = it },
                    label = { Text("Tần suất (ví dụ: 2 lần/ngày)") },
                    modifier = Modifier.fillMaxWidth()
                )
                
                Spacer(modifier = Modifier.height(4.dp))
                
                // Photo capture area
                if (capturedImagePath != null) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        AsyncImage(
                            model = capturedImagePath,
                            contentDescription = "Ảnh chụp thuốc",
                            modifier = Modifier
                                .size(60.dp)
                                .clip(RoundedCornerShape(8.dp)),
                            contentScale = ContentScale.Crop
                        )
                        TextButton(onClick = { capturedImagePath = null }) {
                            Text("Xóa ảnh", color = Color.Red)
                        }
                    }
                } else {
                    OutlinedButton(
                        onClick = {
                            val directory = File(context.filesDir, "medications").apply { mkdirs() }
                            val file = File(directory, "med_${System.currentTimeMillis()}.jpg")
                            tempPhotoFile = file
                            val authority = "${context.packageName}.fileprovider"
                            try {
                                val uri = androidx.core.content.FileProvider.getUriForFile(context, authority, file)
                                takePictureLauncher.launch(uri)
                            } catch (e: Exception) {
                                // Fallback
                            }
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Default.CameraAlt, contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Chụp ảnh gói thuốc")
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (name.isNotBlank()) {
                        onConfirm(name, dosage, frequency, prefilledDisease, capturedImagePath)
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF00796B))
            ) {
                Text("Lưu")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Hủy")
            }
        }
    )
}

@Composable
fun HealthMetricChart(metrics: List<HealthMetric>) {
    if (metrics.size < 2) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(180.dp)
                .background(Color.Gray.copy(alpha = 0.1f), shape = RoundedCornerShape(16.dp)),
            contentAlignment = Alignment.Center
        ) {
            Text("Cần tối thiểu 2 chỉ số để vẽ biểu đồ xu hướng", color = Color.Gray, style = MaterialTheme.typography.bodyMedium)
        }
        return
    }

    val sortedMetrics = metrics.sortedBy { it.date }
    val maxValue = sortedMetrics.maxOf { it.value }
    val minValue = sortedMetrics.minOf { it.value }
    val valueRange = if (maxValue == minValue) 10.0 else maxValue - minValue

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .height(200.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White.copy(alpha = 0.05f)),
        shape = RoundedCornerShape(16.dp)
    ) {
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 28.dp, vertical = 20.dp)
        ) {
            val width = this.size.width
            val height = this.size.height
            val pointsCount = sortedMetrics.size
            val xInterval = width / (pointsCount - 1)

            val strokeWidthPx = 3.dp.toPx()
            val pointRadiusPx = 5.dp.toPx()
            val textOffsetPx = 8.dp.toPx()
            val labelTextSize = 10.dp.toPx()

            val points = sortedMetrics.mapIndexed { idx, m ->
                val x = idx * xInterval
                val y = height - ((m.value - minValue) / valueRange * height).toFloat()
                Offset(x, y)
            }

            // Draw connecting lines
            val path = androidx.compose.ui.graphics.Path().apply {
                moveTo(points[0].x, points[0].y)
                for (i in 1 until points.size) {
                    lineTo(points[i].x, points[i].y)
                }
            }

            drawPath(
                path = path,
                color = Color(0xFF00796B),
                style = androidx.compose.ui.graphics.drawscope.Stroke(width = strokeWidthPx)
            )

            // Draw points and label texts
            val paint = android.graphics.Paint().apply {
                color = android.graphics.Color.GRAY
                textSize = labelTextSize
                textAlign = android.graphics.Paint.Align.CENTER
            }

            points.forEach { pt ->
                drawCircle(
                    color = Color(0xFF004D40),
                    radius = pointRadiusPx,
                    center = pt
                )
            }

            drawIntoCanvas { canvas ->
                points.forEachIndexed { idx, pt ->
                    val metric = sortedMetrics[idx]
                    val label = if (metric.valueSecondary != null) {
                        "${metric.value.toInt()}/${metric.valueSecondary.toInt()}"
                    } else {
                        "${metric.value.toInt()}"
                    }
                    canvas.nativeCanvas.drawText(label, pt.x, pt.y - textOffsetPx, paint)
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddHealthMetricDialog(
    onDismiss: () -> Unit,
    onConfirm: (String, Double, Double?, String) -> Unit
) {
    var selectedType by remember { mutableStateOf("Huyết áp") }
    var valueStr by remember { mutableStateOf("") }
    var valueSecondaryStr by remember { mutableStateOf("") }
    var notes by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Thêm chỉ số sức khỏe mới", fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                // Type selector
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf("Huyết áp", "Đường huyết", "Cân nặng").forEach { type ->
                        FilterChip(
                            selected = selectedType == type,
                            onClick = { selectedType = type },
                            label = { Text(type) }
                        )
                    }
                }

                if (selectedType == "Huyết áp") {
                    OutlinedTextField(
                        value = valueStr,
                        onValueChange = { valueStr = it },
                        label = { Text("Tâm thu (Systolic - mmHg)") },
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = valueSecondaryStr,
                        onValueChange = { valueSecondaryStr = it },
                        label = { Text("Tâm trương (Diastolic - mmHg)") },
                        modifier = Modifier.fillMaxWidth()
                    )
                } else {
                    val label = if (selectedType == "Đường huyết") "Đường huyết (mg/dL)" else "Cân nặng (kg)"
                    OutlinedTextField(
                        value = valueStr,
                        onValueChange = { valueStr = it },
                        label = { Text(label) },
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("Ghi chú") },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val v = valueStr.toDoubleOrNull() ?: 0.0
                    val vSec = valueSecondaryStr.toDoubleOrNull()
                    onConfirm(selectedType, v, vSec, notes)
                },
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF00796B))
            ) {
                Text("Lưu")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Hủy")
            }
        }
    )
}

