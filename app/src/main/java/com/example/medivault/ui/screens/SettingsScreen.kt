package com.example.medivault.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.platform.LocalContext
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.medivault.data.database.Reminder
import com.example.medivault.data.database.Member
import com.example.medivault.data.database.Medication
import com.example.medivault.ui.viewmodel.HealthViewModel
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    viewModel: HealthViewModel,
    onBackClick: () -> Unit,
    onLogout: () -> Unit
) {
    val context = LocalContext.current
    val allReminders by viewModel.allReminders.collectAsState()
    val allMembers by viewModel.allMembers.collectAsState()
    val isDark by viewModel.isDarkMode.collectAsState()
    val currentUser by viewModel.currentUser.collectAsState()
    val scope = rememberCoroutineScope()

    var showAddReminderDialog by remember { mutableStateOf(false) }

    val gradientColors = if (isDark) {
        listOf(Color(0xFF0F172A), Color(0xFF1E293B), Color(0xFF0F172A))
    } else {
        listOf(Color(0xFFF0F4F8), Color(0xFFE6EFFD), Color(0xFFF0F4F8))
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Cài đặt hệ thống", fontWeight = FontWeight.Bold, color = Color.White) },
                navigationIcon = {
                    IconButton(onClick = onBackClick) {
                        Icon(Icons.Default.ArrowBack, contentDescription = "Quay lại", tint = Color.White)
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = Color(0xFF00695C)
                )
            )
        }
    ) { paddingValues ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .background(Brush.verticalGradient(colors = gradientColors))
        ) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // --- ACCOUNT PROFILE SECTION ---
                item {
                    Text(
                        text = "Tài khoản của tôi",
                        fontWeight = FontWeight.Bold,
                        fontSize = 16.sp,
                        color = if (isDark) Color.White else Color(0xFF004D40)
                    )
                }

                item {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.9f))
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(50.dp)
                                        .background(Color(0xFF00796B).copy(alpha = 0.1f), shape = RoundedCornerShape(25.dp)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(Icons.Default.AccountCircle, contentDescription = null, tint = Color(0xFF00796B), modifier = Modifier.size(36.dp))
                                }
                                Spacer(modifier = Modifier.width(16.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = currentUser?.displayName ?: "Người dùng MediVault",
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 16.sp
                                    )
                                    Text(
                                        text = currentUser?.email ?: "Chưa đăng nhập tài khoản",
                                        fontSize = 13.sp,
                                        color = Color.Gray
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.height(16.dp))
                            Button(
                                onClick = onLogout,
                                modifier = Modifier.fillMaxWidth(),
                                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFC62828)),
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Icon(Icons.Default.ExitToApp, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Đăng xuất tài khoản")
                            }
                        }
                    }
                }

                // --- GEMINI API KEY SECTION ---
                item {
                    val userApiKey by viewModel.userApiKey.collectAsState()
                    var localApiKey by remember { mutableStateOf(userApiKey) }
                    var isKeyVisible by remember { mutableStateOf(false) }

                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(
                            containerColor = if (isDark) Color(0xFF1E293B) else Color.White
                        ),
                        shape = RoundedCornerShape(16.dp),
                        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Text(
                                text = "Cấu hình Gemini API Key",
                                fontWeight = FontWeight.Bold,
                                fontSize = 16.sp,
                                color = if (isDark) Color.White else Color(0xFF004D40)
                            )
                            Text(
                                text = "Nhập Gemini API Key cá nhân để sử dụng tính năng tra cứu AI không giới hạn. Lấy key miễn phí tại Google AI Studio.",
                                fontSize = 13.sp,
                                color = if (isDark) Color.White else Color.Black
                            )
                            OutlinedTextField(
                                value = localApiKey,
                                onValueChange = { localApiKey = it },
                                modifier = Modifier.fillMaxWidth(),
                                placeholder = { Text("Dán API Key tại đây...") },
                                singleLine = true,
                                visualTransformation = if (isKeyVisible) VisualTransformation.None else PasswordVisualTransformation(),
                                trailingIcon = {
                                    IconButton(onClick = { isKeyVisible = !isKeyVisible }) {
                                        Icon(
                                            imageVector = if (isKeyVisible) Icons.Default.Visibility else Icons.Default.VisibilityOff,
                                            contentDescription = null
                                        )
                                    }
                                }
                            )
                            Button(
                                onClick = {
                                    viewModel.saveUserApiKey(localApiKey)
                                    android.widget.Toast.makeText(context, "Đã lưu API Key thành công!", android.widget.Toast.LENGTH_SHORT).show()
                                },
                                modifier = Modifier.fillMaxWidth(),
                                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF00796B)),
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Text("Lưu cấu hình API Key")
                            }
                        }
                    }
                }

                // --- REMINDERS CONFIGURATION SECTION ---
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Lịch nhắc nhở uống thuốc",
                            fontWeight = FontWeight.Bold,
                            fontSize = 16.sp,
                            color = if (isDark) Color.White else Color(0xFF004D40)
                        )
                        Button(
                            onClick = { showAddReminderDialog = true },
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF00796B)),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Thêm nhắc nhở")
                        }
                    }
                }

                if (allReminders.isEmpty()) {
                    item {
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.5f))
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(24.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center
                            ) {
                                Icon(Icons.Default.NotificationsOff, contentDescription = null, tint = Color.Gray, modifier = Modifier.size(48.dp))
                                Spacer(modifier = Modifier.height(12.dp))
                                Text("Chưa cài đặt lịch nhắc nhở nào", color = Color.Gray, fontSize = 14.sp)
                            }
                        }
                    }
                } else {
                    items(allReminders) { reminder ->
                        val member = allMembers.firstOrNull { it.id == reminder.memberId }
                        val memberName = member?.name ?: "Thành viên"

                        ReminderSettingsCard(
                            reminder = reminder,
                            memberName = memberName,
                            onToggle = {
                                viewModel.toggleReminder(reminder, "Thuốc điều trị", "Liều chỉ định", memberName)
                            },
                            onDelete = {
                                viewModel.deleteReminder(reminder)
                            }
                        )
                    }
                }
            }
        }
    }

    if (showAddReminderDialog) {
        GlobalAddReminderDialog(
            members = allMembers,
            viewModel = viewModel,
            onDismiss = { showAddReminderDialog = false }
        )
    }
}

@Composable
fun ReminderSettingsCard(
    reminder: Reminder,
    memberName: String,
    onToggle: () -> Unit,
    onDelete: () -> Unit
) {
    val dayMapping = mapOf(
        "2" to "T2", "3" to "T3", "4" to "T4", "5" to "T5", "6" to "T6", "7" to "T7", "8" to "CN"
    )
    val formattedDays = reminder.daysOfWeek.split(",")
        .mapNotNull { dayMapping[it.trim()] }
        .joinToString(", ")

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.9f)
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                Icon(
                    imageVector = Icons.Default.Alarm,
                    contentDescription = null,
                    tint = Color(0xFF00796B),
                    modifier = Modifier.size(36.dp)
                )
                Spacer(modifier = Modifier.width(16.dp))
                Column {
                    Text(
                        text = reminder.time,
                        fontSize = 24.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFF00796B)
                    )
                    Text(
                        text = "$memberName | Lặp lại: $formattedDays",
                        fontSize = 13.sp,
                        color = Color.Gray
                    )
                }
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                Switch(
                    checked = reminder.isActive,
                    onCheckedChange = { onToggle() },
                    colors = SwitchDefaults.colors(checkedThumbColor = Color(0xFF00796B))
                )
                Spacer(modifier = Modifier.width(8.dp))
                IconButton(onClick = onDelete) {
                    Icon(
                        imageVector = Icons.Default.Delete,
                        contentDescription = "Xóa nhắc nhở",
                        tint = Color(0xFFC62828)
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GlobalAddReminderDialog(
    members: List<Member>,
    viewModel: HealthViewModel,
    onDismiss: () -> Unit
) {
    var selectedMember by remember { mutableStateOf<Member?>(null) }
    var selectedMedication by remember { mutableStateOf<Medication?>(null) }
    var hour by remember { mutableStateOf("08") }
    var minute by remember { mutableStateOf("00") }

    val days = listOf("2", "3", "4", "5", "6", "7", "8")
    val dayMapping = mapOf(
        "2" to "Thứ 2", "3" to "Thứ 3", "4" to "Thứ 4", "5" to "Thứ 5", "6" to "Thứ 6", "7" to "Thứ 7", "8" to "Chủ nhật"
    )
    val selectedDays = remember { mutableStateListOf("2", "3", "4", "5", "6", "7", "8") }

    var memberMenuExpanded by remember { mutableStateOf(false) }
    var medMenuExpanded by remember { mutableStateOf(false) }

    // Fetch medications of selected member
    val scope = rememberCoroutineScope()
    var medicationsList by remember { mutableStateOf<List<Medication>>(emptyList()) }

    LaunchedEffect(selectedMember) {
        if (selectedMember != null) {
            viewModel.selectMember(selectedMember!!.id)
            val list = viewModel.selectedMemberMedications.value
            medicationsList = list
            selectedMedication = list.firstOrNull()
        } else {
            medicationsList = emptyList()
            selectedMedication = null
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Thêm lịch báo nhắc thuốc", fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                // Member Selector Dropdown
                Text("Chọn thành viên:", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.bodyMedium)
                Box {
                    OutlinedButton(
                        onClick = { memberMenuExpanded = true },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(selectedMember?.name ?: "Bấm để chọn thành viên")
                    }
                    DropdownMenu(
                        expanded = memberMenuExpanded,
                        onDismissRequest = { memberMenuExpanded = false }
                    ) {
                        members.forEach { m ->
                            DropdownMenuItem(
                                text = { Text(m.name) },
                                onClick = {
                                    selectedMember = m
                                    memberMenuExpanded = false
                                }
                            )
                        }
                    }
                }

                // Medication Selector Dropdown
                if (selectedMember != null) {
                    Text("Chọn thuốc cần nhắc:", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.bodyMedium)
                    Box {
                        OutlinedButton(
                            onClick = { medMenuExpanded = true },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(selectedMedication?.name ?: "Bấm để chọn thuốc")
                        }
                        DropdownMenu(
                            expanded = medMenuExpanded,
                            onDismissRequest = { medMenuExpanded = false }
                        ) {
                            medicationsList.forEach { med ->
                                DropdownMenuItem(
                                    text = { Text("${med.name} (${med.dosage})") },
                                    onClick = {
                                        selectedMedication = med
                                        medMenuExpanded = false
                                    }
                                )
                            }
                        }
                    }
                }

                // Time picker
                Text("Chọn thời gian nhắc nhở:", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.bodyMedium)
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

                // Days selection
                Text("Ngày lặp lại:", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.bodyMedium)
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
                    if (selectedMember != null && selectedMedication != null) {
                        val finalHour = hour.padStart(2, '0')
                        val finalMinute = minute.padStart(2, '0')
                        viewModel.addReminder(
                            selectedMedication!!,
                            "$finalHour:$finalMinute",
                            selectedDays.joinToString(","),
                            selectedMember!!.name
                        )
                        onDismiss()
                    }
                },
                enabled = selectedMember != null && selectedMedication != null,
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
