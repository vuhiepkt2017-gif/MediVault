package com.example.medivault.ui.screens

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.browser.customtabs.CustomTabsIntent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.ui.graphics.Color
import com.example.medivault.ui.viewmodel.HealthViewModel
import java.io.File

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MedicineLookupScreen(
    viewModel: HealthViewModel,
    onBackClick: () -> Unit
) {
    val context = LocalContext.current
    val searchQuery by viewModel.searchQuery.collectAsState()
    val searchResults by viewModel.searchResults.collectAsState()
    val isOcrProcessing by viewModel.isOcrProcessing.collectAsState()
    val isSearching by viewModel.isSearching.collectAsState()
    val isDark by viewModel.isDarkMode.collectAsState()

    var tempPhotoFile by remember { mutableStateOf<File?>(null) }

    val ocrCameraLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture()
    ) { success ->
        if (success && tempPhotoFile != null) {
            val bitmap = BitmapFactory.decodeFile(tempPhotoFile!!.absolutePath)
            if (bitmap != null) {
                viewModel.processOcr(bitmap)
            }
        }
    }

    val gradientColors = if (isDark) {
        listOf(Color(0xFF0F172A), Color(0xFF1E293B), Color(0xFF0F172A))
    } else {
        listOf(Color(0xFFF0F4F8), Color(0xFFE6EFFD), Color(0xFFF0F4F8))
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Tra cứu & Nhận dạng thuốc", fontWeight = FontWeight.Bold, color = Color.White) },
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
            var searchMode by remember { mutableStateOf("name") } // "name" or "indication"
            var localQuery by remember { mutableStateOf(searchQuery) }

            LaunchedEffect(searchQuery) {
                localQuery = searchQuery
            }

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // Search Mode Selection Row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    FilterChip(
                        selected = searchMode == "name",
                        onClick = { 
                            searchMode = "name"
                            if (localQuery.isNotBlank()) {
                                viewModel.searchMedicine(localQuery, "name")
                            }
                        },
                        label = { Text("Tra cứu theo tên thuốc") }
                    )
                    FilterChip(
                        selected = searchMode == "indication",
                        onClick = { 
                            searchMode = "indication"
                            if (localQuery.isNotBlank()) {
                                viewModel.searchMedicine(localQuery, "indication")
                            }
                        },
                        label = { Text("Tra cứu theo tác dụng") }
                    )
                }

                // Search Input Row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = localQuery,
                        onValueChange = { localQuery = it },
                        placeholder = { 
                            Text(
                                if (searchMode == "name") "Nhập tên thuốc..." 
                                else "Nhập tác dụng thuốc..."
                            )
                        },
                        leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                        modifier = Modifier.weight(1f),
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                        keyboardActions = KeyboardActions(onSearch = {
                            viewModel.searchMedicine(localQuery, searchMode)
                        })
                    )

                    Button(
                        onClick = { viewModel.searchMedicine(localQuery, searchMode) },
                        modifier = Modifier.height(56.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF00796B)),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text("Tìm")
                    }

                    IconButton(
                        onClick = {
                            val directory = File(context.filesDir, "ocr_temp").apply { mkdirs() }
                            val file = File(directory, "ocr_${System.currentTimeMillis()}.jpg")
                            tempPhotoFile = file
                            val authority = "${context.packageName}.fileprovider"
                            try {
                                val uri = androidx.core.content.FileProvider.getUriForFile(context, authority, file)
                                ocrCameraLauncher.launch(uri)
                            } catch (e: Exception) {
                                viewModel.searchMedicine("Paracetamol", searchMode)
                            }
                        },
                        modifier = Modifier
                            .size(56.dp)
                            .background(Color(0xFF00796B), shape = RoundedCornerShape(12.dp))
                    ) {
                        Icon(Icons.Default.CameraAlt, contentDescription = "Quét ảnh", tint = Color.White)
                    }
                }

                if (isOcrProcessing) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            CircularProgressIndicator(color = Color(0xFF00796B))
                            Spacer(modifier = Modifier.height(8.dp))
                            Text("AI đang nhận diện chữ viết trên hộp thuốc...", style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                }

                if (isSearching) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            CircularProgressIndicator(color = Color(0xFF00796B))
                            Spacer(modifier = Modifier.height(8.dp))
                            Text("AI đang tra cứu và phân tích độ phù hợp của thuốc...", style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                }

                Divider()

                // Search Results Section
                if (searchResults.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                        contentAlignment = Alignment.Center
                    ) {
                        if (searchQuery.isBlank()) {
                            Text(
                                "Nhập tên thuốc hoặc quét ảnh hộp thuốc bằng AI để bắt đầu tra cứu.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.outline
                            )
                        } else {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(16.dp),
                                modifier = Modifier.padding(24.dp)
                            ) {
                                Text(
                                    "Không tìm thấy kết quả offline cho: \"$searchQuery\"",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.outline
                                )
                                Button(
                                    onClick = {
                                        val url = if (searchMode == "name") {
                                            "https://hellobacsi.com/search/?q=${Uri.encode(searchQuery)}"
                                        } else {
                                            "https://www.google.com/search?q=thuốc+điều+trị+${Uri.encode(searchQuery)}"
                                        }
                                        try {
                                            val customTabsIntent = CustomTabsIntent.Builder().build()
                                            customTabsIntent.launchUrl(context, Uri.parse(url))
                                        } catch (e: Exception) {
                                            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url))
                                            context.startActivity(intent)
                                        }
                                    },
                                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF00796B)),
                                    shape = RoundedCornerShape(12.dp)
                                ) {
                                    Icon(Icons.Default.Search, contentDescription = null)
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        if (searchMode == "name") "Tìm tên thuốc trên HelloBacsi"
                                        else "Tìm tác dụng thuốc trên Google"
                                    )
                                }
                            }
                        }
                    }
                } else {
                    Text(
                        "Kết quả tìm thấy (${searchResults.size}):",
                        fontWeight = FontWeight.Bold,
                        style = MaterialTheme.typography.titleMedium
                    )

                    LazyColumn(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        items(searchResults) { medicine ->
                            MedicineInfoCard(medicine = medicine)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun MedicineInfoCard(medicine: com.example.medivault.ui.viewmodel.MedicineDetails) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                medicine.name,
                fontWeight = FontWeight.Bold,
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.primary
            )
            Text(
                "Hoạt chất: ${medicine.activeIngredient}",
                fontWeight = FontWeight.SemiBold,
                style = MaterialTheme.typography.bodyMedium
            )
            Divider()

            // Suitability Warning
            medicine.suitabilityWarning?.let { warning ->
                if (warning.isNotBlank()) {
                    val isSafe = warning.contains("an toàn", ignoreCase = true)
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(
                            containerColor = if (isSafe) Color(0xFFE0F2F1) else Color(0xFFFFEBEE)
                        ),
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = if (isSafe) Icons.Default.CheckCircle else Icons.Default.Warning,
                                contentDescription = null,
                                tint = if (isSafe) Color(0xFF00796B) else Color(0xFFC62828),
                                modifier = Modifier.size(24.dp)
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Column {
                                Text(
                                    text = if (isSafe) "Phù hợp gia đình:" else "Cảnh báo độ phù hợp:",
                                    fontWeight = FontWeight.Bold,
                                    color = if (isSafe) Color(0xFF00796B) else Color(0xFFC62828),
                                    fontSize = 14.sp
                                )
                                Text(
                                    text = warning,
                                    fontSize = 13.sp,
                                    color = if (isSafe) Color(0xFF004D40) else Color(0xFFB71C1C)
                                )
                            }
                        }
                    }
                    Divider()
                }
            }

            Text(
                "Chỉ định điều trị:",
                fontWeight = FontWeight.Bold,
                style = MaterialTheme.typography.bodyMedium
            )
            Text(medicine.indication, style = MaterialTheme.typography.bodyMedium)
            
            Text(
                "Hướng dẫn sử dụng:",
                fontWeight = FontWeight.Bold,
                style = MaterialTheme.typography.bodyMedium
            )
            Text(medicine.usageInstructions, style = MaterialTheme.typography.bodyMedium)

            Text(
                "Tác dụng phụ lưu ý:",
                fontWeight = FontWeight.Bold,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.error
            )
            Text(medicine.sideEffects, style = MaterialTheme.typography.bodyMedium)
        }
    }
}
