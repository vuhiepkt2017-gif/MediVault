package com.example.medivault.ui.viewmodel

import android.app.Application
import android.content.Context
import android.graphics.Bitmap
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.medivault.data.database.AppDatabase
import com.example.medivault.data.database.Member
import com.example.medivault.data.database.Medication
import com.example.medivault.data.database.Prescription
import com.example.medivault.data.database.Reminder
import com.example.medivault.data.database.HealthMetric
import com.example.medivault.data.repository.HealthRepository
import com.example.medivault.data.repository.FirebaseSyncManager
import com.example.medivault.utils.OcrAnalyzer
import com.example.medivault.utils.ReminderScheduler
import com.example.medivault.utils.GeminiClient
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.GoogleAuthProvider
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import java.time.LocalDate
import android.graphics.pdf.PdfDocument
import android.graphics.Paint
import android.graphics.Canvas
import android.graphics.Typeface
import android.os.Environment
import java.io.File
import java.io.FileOutputStream

data class MedicineDetails(
    val name: String,
    val activeIngredient: String,
    val indication: String,
    val sideEffects: String,
    val usageInstructions: String,
    val suitabilityWarning: String? = null
)

class HealthViewModel(application: Application) : AndroidViewModel(application) {

    private val sharedPrefs = application.getSharedPreferences("medivault_prefs", Context.MODE_PRIVATE)
    val isDarkMode = MutableStateFlow(sharedPrefs.getBoolean("dark_mode", false))
    val userApiKey = MutableStateFlow(sharedPrefs.getString("user_api_key", "") ?: "")

    fun toggleTheme() {
        val nextMode = !isDarkMode.value
        sharedPrefs.edit().putBoolean("dark_mode", nextMode).apply()
        isDarkMode.value = nextMode
    }

    fun saveUserApiKey(key: String) {
        sharedPrefs.edit().putString("user_api_key", key).apply()
        userApiKey.value = key
        GeminiClient.customApiKey = key.ifBlank { null }
    }

    private val repository: HealthRepository = HealthRepository(AppDatabase.getDatabase(application).memberDao())
    val allMembers: StateFlow<List<Member>> = repository.allMembers.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000),
        emptyList()
    )

    private val _selectedMemberId = MutableStateFlow<Long?>(null)
    val selectedMemberId: StateFlow<Long?> = _selectedMemberId

    @OptIn(ExperimentalCoroutinesApi::class)
    val selectedMember: StateFlow<Member?> = _selectedMemberId
        .flatMapLatest { id ->
            if (id != null) repository.getMemberById(id) else flowOf(null)
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    @OptIn(ExperimentalCoroutinesApi::class)
    val selectedMemberPrescriptions: StateFlow<List<Prescription>> = _selectedMemberId
        .flatMapLatest { id ->
            if (id != null) repository.getPrescriptionsByMember(id) else flowOf(emptyList())
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    @OptIn(ExperimentalCoroutinesApi::class)
    val selectedMemberMedications: StateFlow<List<Medication>> = _selectedMemberId
        .flatMapLatest { id ->
            if (id != null) repository.getMedicationsByMember(id) else flowOf(emptyList())
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    @OptIn(ExperimentalCoroutinesApi::class)
    val selectedMemberReminders: StateFlow<List<Reminder>> = _selectedMemberId
        .flatMapLatest { id ->
            if (id != null) repository.getRemindersByMember(id) else flowOf(emptyList())
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    @OptIn(ExperimentalCoroutinesApi::class)
    val selectedMemberHealthMetrics: StateFlow<List<HealthMetric>> = _selectedMemberId
        .flatMapLatest { id ->
            if (id != null) repository.getHealthMetricsByMember(id) else flowOf(emptyList())
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val allReminders: StateFlow<List<Reminder>> = repository.getAllReminders().stateIn(
        viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList()
    )

    private val _interactionWarning = MutableStateFlow<String?>(null)
    val interactionWarning: StateFlow<String?> = _interactionWarning

    // Search state
    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery

    private val _searchResults = MutableStateFlow<List<MedicineDetails>>(emptyList())
    val searchResults: StateFlow<List<MedicineDetails>> = _searchResults

    private val _isOcrProcessing = MutableStateFlow(false)
    val isOcrProcessing: StateFlow<Boolean> = _isOcrProcessing

    private val _isSearching = MutableStateFlow(false)
    val isSearching: StateFlow<Boolean> = _isSearching

    // Firebase Auth & Sync
    private val firebaseAuth = FirebaseAuth.getInstance()
    val currentUser = MutableStateFlow<FirebaseUser?>(firebaseAuth.currentUser)
    private val syncManager = FirebaseSyncManager(AppDatabase.getDatabase(application).memberDao())

    init {
        GeminiClient.customApiKey = userApiKey.value.ifBlank { null }
        currentUser.value?.let { user ->
            syncManager.syncFromCloud(user.uid, viewModelScope)
        }
    }

    fun signInWithGoogle(idToken: String) {
        val credential = GoogleAuthProvider.getCredential(idToken, null)
        firebaseAuth.signInWithCredential(credential)
            .addOnSuccessListener { authResult ->
                currentUser.value = authResult.user
                authResult.user?.let { user ->
                    syncManager.syncFromCloud(user.uid, viewModelScope)
                }
            }
    }

    fun signOut() {
        firebaseAuth.signOut()
        currentUser.value = null
    }

    // Mock medicine database for lookup fallback
    private val mockMedicineDb = listOf(
        MedicineDetails("Paracetamol", "Paracetamol (Acetaminophen) 500mg", "Giảm đau nhẹ đến vừa, hạ sốt (nhức đầu, đau răng, cảm cúm, sốt).", "Tổn thương gan nếu dùng quá liều hoặc dùng chung với bia rượu.", "Uống 1-2 viên mỗi 4-6 giờ khi cần. Không quá 8 viên/ngày."),
        MedicineDetails("Amoxicillin", "Amoxicillin 500mg (Kháng sinh)", "Điều trị các bệnh nhiễm trùng đường hô hấp, tai mũi họng, da, đường tiết niệu.", "Tiêu chảy, buồn nôn, nổi mẩn đỏ dị ứng da.", "Uống ngày 2-3 lần sau ăn, mỗi lần 1 viên theo chỉ định bác sĩ."),
        MedicineDetails("Ibuprofen", "Ibuprofen 400mg (Kháng viêm phi steroid)", "Giảm đau trung bình (đau khớp, đau răng, đau bụng kinh), giảm viêm sưng.", "Đau dạ dày, viêm loét dạ dày tá tràng, ợ nóng.", "Uống ngày 2-3 lần sau khi ăn no, mỗi lần 1 viên."),
        MedicineDetails("Cetirizine", "Cetirizine Hydrochloride 10mg", "Điều trị viêm mũi dị ứng, hắt hơi, sổ mũi, nổi mề đay, ngứa dị ứng.", "Buồn ngủ nhẹ, khô miệng, mệt mỏi.", "Uống 1 viên vào buổi tối trước khi đi ngủ."),
        MedicineDetails("Amlodipine", "Amlodipine 5mg", "Điều trị tăng huyết áp, đau thắt ngực ổn định.", "Phù cổ chân, nhức đầu, đỏ bừng mặt, chóng mặt.", "Uống 1 viên duy nhất vào một giờ cố định trong ngày (thường buổi sáng)."),
        MedicineDetails("Metformin", "Metformin Hydrochloride 850mg", "Kiểm soát đường huyết ở bệnh nhân tiểu đường tuýp 2.", "Rối loạn tiêu hóa (đầy hơi, tiêu chảy, chán ăn).", "Uống 1 viên ngay trong hoặc sau bữa ăn tối."),
        MedicineDetails("Berberin", "Berberin Clorid 100mg", "Điều trị tiêu chảy, lỵ trực khuẩn, viêm đường ruột, đau bụng, đầy bụng.", "Táo bón nhẹ nếu dùng liều cao kéo dài.", "Uống 2-4 viên mỗi lần, ngày 2 lần trước bữa ăn."),
        MedicineDetails("Phosphalugel (Thuốc chữ P)", "Nhôm phosphat keo 20%", "Điều trị đau dạ dày, viêm dạ dày cấp và mãn tính, trào ngược dạ dày thực quản, thừa axit dịch vị.", "Táo bón nhẹ (nên uống nhiều nước).", "Uống 1-2 gói khi có cơn đau hoặc sau bữa ăn."),
        MedicineDetails("Decolgen", "Paracetamol, Phenylephrine, Chlorpheniramine", "Điều trị cảm cúm, ho, sổ mũi, nghẹt mũi, hắt hơi, sốt, đau nhức đầu.", "Buồn ngủ, khô miệng.", "Uống 1-2 viên mỗi lần, ngày 3-4 lần sau ăn."),
        MedicineDetails("Smecta", "Dioctahedral smectite 3g", "Điều trị tiêu chảy cấp và mãn tính, giảm đau bụng do bệnh thực quản, dạ dày và đại tràng.", "Táo bón nhẹ.", "Hòa tan 1 gói với nước ấm, uống 2-3 gói/ngày.")
    )

    fun selectMember(memberId: Long) {
        _selectedMemberId.value = memberId
        checkDrugInteractions(memberId)
    }

    fun addMember(
        name: String,
        age: Int,
        gender: String,
        height: String,
        weight: String,
        allergies: String,
        underlyingDiseases: String
    ) {
        viewModelScope.launch {
            val newMember = Member(
                name = name,
                age = age,
                gender = gender,
                height = height,
                weight = weight,
                allergies = allergies,
                underlyingDiseases = underlyingDiseases,
                medicalHistory = "",
                bloodType = ""
            )
            val newId = repository.insertMember(newMember)
            currentUser.value?.let { user ->
                syncManager.pushMember(user.uid, newMember.copy(id = newId), viewModelScope)
            }
        }
    }

    fun deleteMember(member: Member) {
        viewModelScope.launch {
            if (_selectedMemberId.value == member.id) {
                _selectedMemberId.value = null
            }
            repository.deleteMember(member)
            currentUser.value?.let { user ->
                syncManager.deleteMember(user.uid, member, viewModelScope)
            }
        }
    }

    fun addMedication(name: String, dosage: String, frequency: String, disease: String, imagePath: String? = null) {
        val memberId = _selectedMemberId.value ?: return
        viewModelScope.launch {
            val newMed = Medication(
                memberId = memberId,
                name = name,
                dosage = dosage,
                frequency = frequency,
                disease = disease,
                dateAdded = LocalDate.now().toString(),
                imagePath = imagePath
            )
            val newId = repository.insertMedication(newMed)
            currentUser.value?.let { user ->
                syncManager.pushMedication(user.uid, newMed.copy(id = newId), viewModelScope)
            }
        }
    }

    fun deleteMedication(medication: Medication) {
        viewModelScope.launch {
            repository.deleteMedication(medication)
            currentUser.value?.let { user ->
                syncManager.deleteMedication(user.uid, medication, viewModelScope)
            }
        }
    }

    fun addPrescription(imagePath: String, date: String, notes: String) {
        val memberId = _selectedMemberId.value ?: return
        viewModelScope.launch {
            val newPrescription = Prescription(
                memberId = memberId,
                imagePath = imagePath,
                date = date,
                notes = notes
            )
            repository.insertPrescription(newPrescription)
        }
    }

    fun searchMedicine(query: String, searchMode: String = "name") {
        _searchQuery.value = query
        if (query.isBlank()) {
            _searchResults.value = emptyList()
            return
        }

        val membersContext = allMembers.value.joinToString("\n") { mbr ->
            "- Họ tên: ${mbr.name}, ${mbr.age} tuổi, Giới tính: ${mbr.gender}. Tiền sử dị ứng: ${mbr.allergies.ifBlank { "Không có dị ứng" }}. Bệnh nền: ${mbr.underlyingDiseases.ifBlank { "Không có" }}."
        }

        _isSearching.value = true
        viewModelScope.launch {
            val result = com.example.medivault.utils.GeminiClient.queryMedicineInfo(query, searchMode, membersContext)
            _isSearching.value = false
            if (result != null) {
                _searchResults.value = listOf(
                    MedicineDetails(
                        name = result.name,
                        activeIngredient = result.activeIngredient,
                        indication = result.indication,
                        sideEffects = result.sideEffects,
                        usageInstructions = result.usageInstructions,
                        suitabilityWarning = result.suitabilityWarning
                    )
                )
            } else {
                performLocalSearch(query)
            }
        }
    }

    private fun performLocalSearch(query: String) {
        val trimmed = query.trim()
        val results = mockMedicineDb.filter {
            it.name.contains(trimmed, ignoreCase = true) ||
            it.activeIngredient.contains(trimmed, ignoreCase = true) ||
            it.indication.contains(trimmed, ignoreCase = true)
        }
        _searchResults.value = results
    }

    fun processOcr(bitmap: Bitmap) {
        _isOcrProcessing.value = true
        viewModelScope.launch {
            val result = com.example.medivault.utils.GeminiClient.queryMedicineFromImage(bitmap)
            _isOcrProcessing.value = false
            if (result != null) {
                _searchResults.value = listOf(
                    MedicineDetails(
                        name = result.name,
                        activeIngredient = result.activeIngredient,
                        indication = result.indication,
                        sideEffects = result.sideEffects,
                        usageInstructions = result.usageInstructions
                    )
                )
                _searchQuery.value = result.name
            } else {
                OcrAnalyzer.analyzeImage(
                    bitmap = bitmap,
                    onSuccess = { textLines ->
                        _isOcrProcessing.value = false
                        val detectedMedicines = mutableListOf<MedicineDetails>()
                        for (line in textLines) {
                            val words = line.split("\\s+".toRegex())
                            for (word in words) {
                                val cleanedWord = word.replace("[^a-zA-Z]".toRegex(), "")
                                val matched = mockMedicineDb.firstOrNull {
                                    it.name.equals(cleanedWord, ignoreCase = true)
                                }
                                if (matched != null && !detectedMedicines.contains(matched)) {
                                    detectedMedicines.add(matched)
                                }
                            }
                        }
                        _searchResults.value = detectedMedicines
                        if (detectedMedicines.isNotEmpty()) {
                            _searchQuery.value = detectedMedicines.first().name
                        } else {
                            _searchQuery.value = "Không tìm thấy tên thuốc"
                        }
                    },
                    onFailure = {
                        _isOcrProcessing.value = false
                        _searchQuery.value = "Lỗi nhận dạng ảnh"
                    }
                )
            }
        }
    }

    // --- REMINDERS LOGIC ---
    fun addReminder(medication: Medication, time: String, daysOfWeek: String, memberName: String) {
        val memberId = _selectedMemberId.value ?: return
        viewModelScope.launch {
            val newReminder = Reminder(
                memberId = memberId,
                medicationId = medication.id,
                time = time,
                daysOfWeek = daysOfWeek,
                isActive = true
            )
            val newId = repository.insertReminder(newReminder)
            val savedReminder = newReminder.copy(id = newId)
            ReminderScheduler.scheduleReminder(
                getApplication(),
                savedReminder,
                medication.name,
                medication.dosage,
                memberName
            )
            currentUser.value?.let { user ->
                syncManager.pushReminder(user.uid, savedReminder, viewModelScope)
            }
        }
    }

    fun deleteReminder(reminder: Reminder) {
        viewModelScope.launch {
            repository.deleteReminder(reminder)
            ReminderScheduler.cancelReminder(getApplication(), reminder.id)
            currentUser.value?.let { user ->
                syncManager.deleteReminder(user.uid, reminder, viewModelScope)
            }
        }
    }

    fun toggleReminder(reminder: Reminder, medicationName: String, dosage: String, memberName: String) {
        viewModelScope.launch {
            val updated = reminder.copy(isActive = !reminder.isActive)
            repository.updateReminder(updated)
            if (updated.isActive) {
                ReminderScheduler.scheduleReminder(
                    getApplication(),
                    updated,
                    medicationName,
                    dosage,
                    memberName
                )
            } else {
                ReminderScheduler.cancelReminder(getApplication(), reminder.id)
            }
            currentUser.value?.let { user ->
                syncManager.pushReminder(user.uid, updated, viewModelScope)
            }
        }
    }

    // --- HEALTH METRICS LOGIC ---
    fun addHealthMetric(type: String, value: Double, valueSecondary: Double? = null, notes: String = "") {
        val memberId = _selectedMemberId.value ?: return
        viewModelScope.launch {
            val metric = HealthMetric(
                memberId = memberId,
                type = type,
                value = value,
                valueSecondary = valueSecondary,
                date = LocalDate.now().toString(),
                notes = notes
            )
            val newId = repository.insertHealthMetric(metric)
            val savedMetric = metric.copy(id = newId)
            currentUser.value?.let { user ->
                syncManager.pushHealthMetric(user.uid, savedMetric, viewModelScope)
            }
        }
    }

    fun deleteHealthMetric(metric: HealthMetric) {
        viewModelScope.launch {
            repository.deleteHealthMetric(metric)
            currentUser.value?.let { user ->
                syncManager.deleteHealthMetric(user.uid, metric, viewModelScope)
            }
        }
    }

    // --- GEMINI DRUG-DRUG INTERACTIONS ---
    fun checkDrugInteractions(memberId: Long) {
        viewModelScope.launch {
            repository.getMedicationsByMember(memberId).firstOrNull()?.let { meds ->
                val medNames = meds.map { it.name }.filter { it.isNotBlank() }
                if (medNames.size > 1) {
                    val warning = GeminiClient.checkDrugInteractions(medNames)
                    _interactionWarning.value = warning
                } else {
                    _interactionWarning.value = null
                }
            }
        }
    }

    // --- GEMINI PRESCRIPTION EXTRACTION ---
    fun extractPrescriptionMedicines(bitmap: Bitmap, memberId: Long) {
        _isOcrProcessing.value = true
        viewModelScope.launch {
            val result = GeminiClient.queryPrescriptionExtraction(bitmap)
            _isOcrProcessing.value = false
            if (result != null) {
                for (med in result.medications) {
                    val newMed = Medication(
                        memberId = memberId,
                        name = med.name,
                        dosage = med.dosage,
                        frequency = med.frequency,
                        disease = med.disease,
                        dateAdded = LocalDate.now().toString()
                    )
                    val newId = repository.insertMedication(newMed)
                    currentUser.value?.let { user ->
                        syncManager.pushMedication(user.uid, newMed.copy(id = newId), viewModelScope)
                    }
                }
                checkDrugInteractions(memberId)
            }
        }
    }

    // --- EXPORT PDF HEALTH REPORT ---
    fun exportMemberPdfReport(context: Context, member: Member, medications: List<Medication>, metrics: List<HealthMetric>): File? {
        val pdfDocument = PdfDocument()
        val pageInfo = PdfDocument.PageInfo.Builder(595, 842, 1).create() // A4 size
        val page = pdfDocument.startPage(pageInfo)
        val canvas = page.canvas
        val paint = Paint()

        // Draw Header
        paint.textSize = 22f
        paint.isFakeBoldText = true
        paint.color = android.graphics.Color.rgb(0, 105, 92) // Teal
        canvas.drawText("HO SO Y TE GIA DINH - MEDIVAULT", 50f, 60f, paint)

        // Draw Line
        paint.strokeWidth = 2f
        paint.color = android.graphics.Color.LTGRAY
        canvas.drawLine(50f, 80f, 545f, 80f, paint)

        // Draw Member Info
        paint.isFakeBoldText = false
        paint.textSize = 14f
        paint.color = android.graphics.Color.BLACK
        var y = 110f
        canvas.drawText("Ho va ten: ${member.name}", 50f, y, paint)
        y += 25f
        canvas.drawText("Tuoi: ${member.age} | Gioi tinh: ${member.gender}", 50f, y, paint)
        y += 25f
        canvas.drawText("Chieu cao: ${member.height} | Can nang: ${member.weight}", 50f, y, paint)
        y += 25f
        canvas.drawText("Di ung: ${member.allergies.ifBlank { "Khong" }}", 50f, y, paint)
        y += 25f
        canvas.drawText("Benh ly nen: ${member.underlyingDiseases.ifBlank { "Khong" }}", 50f, y, paint)

        // Draw Medications Section
        y += 40f
        paint.isFakeBoldText = true
        paint.textSize = 16f
        paint.color = android.graphics.Color.rgb(0, 105, 92)
        canvas.drawText("DANH SACH THUOC DANG SU DUNG", 50f, y, paint)
        paint.isFakeBoldText = false
        paint.textSize = 12f
        paint.color = android.graphics.Color.BLACK
        y += 20f

        if (medications.isEmpty()) {
            canvas.drawText("Chua co thuoc nao duoc dang ky.", 50f, y, paint)
            y += 25f
        } else {
            for (med in medications) {
                canvas.drawText("- ${med.name} (${med.dosage}) - ${med.frequency} [Dieu tri: ${med.disease}]", 50f, y, paint)
                y += 20f
                if (y > 750f) break
            }
        }

        // Draw Health Metrics Section
        y += 30f
        paint.isFakeBoldText = true
        paint.textSize = 16f
        paint.color = android.graphics.Color.rgb(0, 105, 92)
        canvas.drawText("CHI SO SUC KHOE MOI NHAT", 50f, y, paint)
        paint.isFakeBoldText = false
        paint.textSize = 12f
        paint.color = android.graphics.Color.BLACK
        y += 20f

        if (metrics.isEmpty()) {
            canvas.drawText("Chua co chi so nao duoc ghi nhan.", 50f, y, paint)
        } else {
            for (m in metrics.take(5)) {
                val secVal = if (m.valueSecondary != null) "/${m.valueSecondary.toInt()}" else ""
                canvas.drawText("- ${m.type}: ${m.value.toInt()}$secVal (${m.date}) - ${m.notes}", 50f, y, paint)
                y += 20f
                if (y > 800f) break
            }
        }

        pdfDocument.finishPage(page)

        val directory = context.getExternalFilesDir(Environment.DIRECTORY_DOCUMENTS)
        val file = File(directory, "health_report_${member.name.replace(" ", "_")}.pdf")
        try {
            pdfDocument.writeTo(FileOutputStream(file))
            pdfDocument.close()
            return file
        } catch (e: Exception) {
            e.printStackTrace()
        }
        pdfDocument.close()
        return null
    }
}
