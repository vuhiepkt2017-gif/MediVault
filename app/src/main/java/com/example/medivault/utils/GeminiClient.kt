package com.example.medivault.utils

import android.graphics.Bitmap
import android.util.Base64
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.nio.charset.StandardCharsets

object GeminiClient {

    // API keys should be configured by the user in Settings (customApiKey)
    // and never hardcoded in public repositories.
    private val apiKeys = emptyList<String>()

    private var currentKeyIndex = 0
    private val failedKeys = java.util.concurrent.ConcurrentHashMap.newKeySet<String>()
    var customApiKey: String? = null

    private fun getKeysToTry(): List<String> {
        val custom = customApiKey
        if (!custom.isNullOrBlank()) {
            return listOf(custom)
        }
        if (apiKeys.isEmpty()) return emptyList()
        val healthyKeys = apiKeys.filter { !failedKeys.contains(it) }
        if (healthyKeys.isNotEmpty()) return healthyKeys
        failedKeys.clear()
        return apiKeys
    }

    suspend fun queryMedicineInfo(
        query: String,
        searchMode: String,
        membersContext: String
    ): MedicineResponse? = withContext(Dispatchers.IO) {
        val searchPrompt = if (searchMode == "name") {
            "Hãy tìm thông tin chi tiết về thuốc có tên: \"$query\"."
        } else {
            "Hãy tìm kiếm và đề xuất các loại thuốc thông dụng có tác dụng điều trị/công dụng: \"$query\"."
        }

        val prompt = """
            Bạn là chuyên gia y tế và dược phẩm. 
            $searchPrompt
            
            Đồng thời, đây là danh sách các thành viên trong gia đình (bao gồm Tên, Tuổi, Giới tính, Tiền sử dị ứng thuốc và Bệnh nền):
            $membersContext
            
            Nhiệm vụ của bạn:
            1. Tra cứu thông tin đầy đủ về thuốc hoặc các thuốc tương ứng.
            2. Phân tích xem các thành phần/hoạt chất của thuốc này có bị chống chỉ định hoặc có nguy cơ gây dị ứng/ảnh hưởng nguy hiểm tới bất kỳ thành viên nào trong danh sách trên hay không. Tránh thành phần thuốc không phù hợp với từng người.
            3. Trả về kết quả duy nhất ở định dạng JSON thô (không có dấu nháy ngược markdown ```json hoặc ```) chứa các trường sau:
               - "name": Tên thuốc (hoặc danh sách các thuốc phù hợp nếu tìm theo tác dụng) (String)
               - "activeIngredient": Hoạt chất chính và hàm lượng (String)
               - "indication": Chỉ định điều trị / Công dụng (String)
               - "usageInstructions": Hướng dẫn sử dụng / Liều dùng (String)
               - "sideEffects": Tác dụng phụ cần lưu ý (String)
               - "suitabilityWarning": Kết quả phân tích độ phù hợp với từng người trong gia đình (Cảnh báo chi tiết rõ ràng nêu đích danh ai dị ứng hoặc chống chỉ định với thành phần nào. Nếu tất cả đều an toàn và phù hợp, ghi "Thuốc an toàn và phù hợp với tất cả thành viên trong gia đình") (String)
            
            Ví dụ định dạng trả về:
            {"name": "...", "activeIngredient": "...", "indication": "...", "usageInstructions": "...", "sideEffects": "...", "suitabilityWarning": "..."}
        """.trimIndent()

        for (key in getKeysToTry()) {
            val result = callGeminiTextOnly(key, prompt)
            if (result != null) {
                try {
                    val obj = JSONObject(result)
                    return@withContext MedicineResponse(
                        name = obj.optString("name", "Không rõ tên"),
                        activeIngredient = obj.optString("activeIngredient", "Chưa xác định"),
                        indication = obj.optString("indication", "Không có thông tin chỉ định"),
                        usageInstructions = obj.optString("usageInstructions", "Chưa có hướng dẫn sử dụng"),
                        sideEffects = obj.optString("sideEffects", "Không có tác dụng phụ nào đáng kể"),
                        suitabilityWarning = obj.optString("suitabilityWarning", "")
                    )
                } catch (e: Exception) {
                    e.printStackTrace()
                }
            }
        }
        return@withContext null
    }

    suspend fun queryMedicineFromImage(
        bitmap: Bitmap
    ): MedicineResponse? = withContext(Dispatchers.IO) {
        val prompt = """
            Hãy nhìn vào hình ảnh hộp thuốc/vỉ thuốc/đơn thuốc này. Hãy xác định tên thuốc chính và trả về thông tin chi tiết của thuốc đó.
            Trả về kết quả duy nhất ở định dạng JSON thô (không có dấu nháy ngược markdown ```json hoặc ```) chứa các trường sau:
            - "name": Tên thuốc (String)
            - "activeIngredient": Hoạt chất chính và hàm lượng (String)
            - "indication": Chỉ định điều trị / Công dụng (String)
            - "usageInstructions": Hướng dẫn sử dụng / Liều dùng (String)
            - "sideEffects": Tác dụng phụ cần lưu ý (String)
            
            Ví dụ định dạng trả về:
            {"name": "...", "activeIngredient": "...", "indication": "...", "usageInstructions": "...", "sideEffects": "..."}
        """.trimIndent()

        val base64Image = bitmapToBase64(bitmap)
        for (key in getKeysToTry()) {
            val result = callGeminiWithImage(key, prompt, base64Image)
            if (result != null) {
                return@withContext result
            }
        }
        return@withContext null
    }

    private fun callGemini(apiKey: String, prompt: String): MedicineResponse? {
        try {
            val url = URL("https://generativelanguage.googleapis.com/v1beta/models/gemini-2.5-flash:generateContent?key=$apiKey")
            val conn = url.openConnection() as HttpURLConnection
            conn.requestMethod = "POST"
            conn.setRequestProperty("Content-Type", "application/json")
            conn.doOutput = true
            conn.connectTimeout = 3000
            conn.readTimeout = 5000

            val requestBody = JSONObject().apply {
                put("contents", JSONArray().put(
                    JSONObject().put("parts", JSONArray().put(
                        JSONObject().put("text", prompt)
                    ))
                ))
            }

            conn.outputStream.use { os ->
                val input = requestBody.toString().toByteArray(StandardCharsets.UTF_8)
                os.write(input, 0, input.size)
            }

            if (conn.responseCode == 200) {
                failedKeys.remove(apiKey)
                val responseText = conn.inputStream.bufferedReader().use { it.readText() }
                return parseGeminiResponse(responseText)
            } else {
                failedKeys.add(apiKey)
            }
        } catch (e: Exception) {
            failedKeys.add(apiKey)
            e.printStackTrace()
        }
        return null
    }

    private fun callGeminiWithImage(apiKey: String, prompt: String, base64Image: String): MedicineResponse? {
        try {
            val url = URL("https://generativelanguage.googleapis.com/v1beta/models/gemini-2.5-flash:generateContent?key=$apiKey")
            val conn = url.openConnection() as HttpURLConnection
            conn.requestMethod = "POST"
            conn.setRequestProperty("Content-Type", "application/json")
            conn.doOutput = true
            conn.connectTimeout = 3000
            conn.readTimeout = 5000

            val inlineData = JSONObject().apply {
                put("mimeType", "image/jpeg")
                put("data", base64Image)
            }

            val requestBody = JSONObject().apply {
                put("contents", JSONArray().put(
                    JSONObject().put("parts", JSONArray().apply {
                        put(JSONObject().put("text", prompt))
                        put(JSONObject().put("inlineData", inlineData))
                    })
                ))
            }

            conn.outputStream.use { os ->
                val input = requestBody.toString().toByteArray(StandardCharsets.UTF_8)
                os.write(input, 0, input.size)
            }

            if (conn.responseCode == 200) {
                failedKeys.remove(apiKey)
                val responseText = conn.inputStream.bufferedReader().use { it.readText() }
                return parseGeminiResponse(responseText)
            } else {
                failedKeys.add(apiKey)
            }
        } catch (e: Exception) {
            failedKeys.add(apiKey)
            e.printStackTrace()
        }
        return null
    }

    private fun parseGeminiResponse(responseText: String): MedicineResponse? {
        try {
            val root = JSONObject(responseText)
            val candidates = root.getJSONArray("candidates")
            if (candidates.length() > 0) {
                val content = candidates.getJSONObject(0).getJSONObject("content")
                val parts = content.getJSONArray("parts")
                if (parts.length() > 0) {
                    var jsonStr = parts.getJSONObject(0).getString("text").trim()
                    
                    if (jsonStr.startsWith("```")) {
                        jsonStr = jsonStr.substringAfter("```json").substringAfter("```").substringBeforeLast("```").trim()
                    }
                    
                    val medJson = JSONObject(jsonStr)
                    return MedicineResponse(
                        name = medJson.optString("name", ""),
                        activeIngredient = medJson.optString("activeIngredient", ""),
                        indication = medJson.optString("indication", ""),
                        usageInstructions = medJson.optString("usageInstructions", ""),
                        sideEffects = medJson.optString("sideEffects", "")
                    )
                }
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }
        return null
    }

    suspend fun checkDrugInteractions(
        medicinesList: List<String>
    ): String? = withContext(Dispatchers.IO) {
        val listStr = medicinesList.joinToString(", ")
        val prompt = """
            Kiểm tra tương tác thuốc giữa các loại thuốc sau: $listStr.
            Hãy phân tích xem các thuốc này có kỵ nhau hoặc gây ra tương tác bất lợi nghiêm trọng nào không.
            Nếu có, hãy cảnh báo cụ thể và đưa ra hướng dẫn sử dụng an toàn hoặc khuyên người dùng liên hệ bác sĩ.
            Trả về câu trả lời bằng tiếng Việt, ngắn gọn, súc tích (khoảng 3-5 câu), dễ hiểu cho người dùng bình thường.
            Nếu không có tương tác bất lợi nào đáng kể, hãy trả về chuỗi trống hoặc câu ngắn báo an toàn.
        """.trimIndent()

        for (key in getKeysToTry()) {
            val result = callGeminiTextOnly(key, prompt)
            if (result != null) {
                return@withContext result
            }
        }
        return@withContext null
    }

    suspend fun queryPrescriptionExtraction(
        bitmap: Bitmap
    ): ExtractedMedicationList? = withContext(Dispatchers.IO) {
        val prompt = """
            Hãy phân tích hình ảnh đơn thuốc/hóa đơn mua thuốc này. Trích xuất danh sách tất cả các loại thuốc có trong đơn thuốc.
            Trả về kết quả duy nhất ở định dạng JSON thô (không có dấu nháy ngược markdown ```json hoặc ```) chứa một mảng các loại thuốc với cấu trúc:
            {
               "medications": [
                  {"name": "Tên thuốc", "dosage": "Liều dùng", "frequency": "Tần suất", "disease": "Dự đoán bệnh điều trị"}
               ]
            }
        """.trimIndent()

        val base64Image = bitmapToBase64(bitmap)
        for (key in getKeysToTry()) {
            val result = callGeminiWithImageText(key, prompt, base64Image)
            if (result != null) {
                try {
                    val root = JSONObject(result)
                    val array = root.getJSONArray("medications")
                    val list = mutableListOf<ExtractedMedication>()
                    for (j in 0 until array.length()) {
                        val obj = array.getJSONObject(j)
                        list.add(
                            ExtractedMedication(
                                name = obj.optString("name", ""),
                                dosage = obj.optString("dosage", ""),
                                frequency = obj.optString("frequency", ""),
                                disease = obj.optString("disease", "")
                            )
                        )
                    }
                    return@withContext ExtractedMedicationList(list)
                } catch (e: Exception) {
                    e.printStackTrace()
                }
            }
        }
        return@withContext null
    }

    private fun callGeminiTextOnly(apiKey: String, prompt: String): String? {
        try {
            val url = URL("https://generativelanguage.googleapis.com/v1beta/models/gemini-2.5-flash:generateContent?key=$apiKey")
            val conn = url.openConnection() as HttpURLConnection
            conn.requestMethod = "POST"
            conn.setRequestProperty("Content-Type", "application/json")
            conn.doOutput = true
            conn.connectTimeout = 3000
            conn.readTimeout = 5000

            val requestBody = JSONObject().apply {
                put("contents", JSONArray().put(
                    JSONObject().put("parts", JSONArray().put(
                        JSONObject().put("text", prompt)
                    ))
                ))
            }

            conn.outputStream.use { os ->
                val input = requestBody.toString().toByteArray(StandardCharsets.UTF_8)
                os.write(input, 0, input.size)
            }

            if (conn.responseCode == 200) {
                failedKeys.remove(apiKey)
                val responseText = conn.inputStream.bufferedReader().use { it.readText() }
                val root = JSONObject(responseText)
                val candidates = root.getJSONArray("candidates")
                if (candidates.length() > 0) {
                    val content = candidates.getJSONObject(0).getJSONObject("content")
                    val parts = content.getJSONArray("parts")
                    if (parts.length() > 0) {
                        var rawText = parts.getJSONObject(0).getString("text").trim()
                        if (rawText.startsWith("```")) {
                            rawText = rawText.substringAfter("```json").substringAfter("```").substringBeforeLast("```").trim()
                        }
                        return rawText
                    }
                }
            } else {
                failedKeys.add(apiKey)
            }
        } catch (e: Exception) {
            failedKeys.add(apiKey)
            e.printStackTrace()
        }
        return null
    }

    private fun callGeminiWithImageText(apiKey: String, prompt: String, base64Image: String): String? {
        try {
            val url = URL("https://generativelanguage.googleapis.com/v1beta/models/gemini-2.5-flash:generateContent?key=$apiKey")
            val conn = url.openConnection() as HttpURLConnection
            conn.requestMethod = "POST"
            conn.setRequestProperty("Content-Type", "application/json")
            conn.doOutput = true
            conn.connectTimeout = 3000
            conn.readTimeout = 5000

            val inlineData = JSONObject().apply {
                put("mimeType", "image/jpeg")
                put("data", base64Image)
            }

            val requestBody = JSONObject().apply {
                put("contents", JSONArray().put(
                    JSONObject().put("parts", JSONArray().apply {
                        put(JSONObject().put("text", prompt))
                        put(JSONObject().put("inlineData", inlineData))
                    })
                ))
            }

            conn.outputStream.use { os ->
                val input = requestBody.toString().toByteArray(StandardCharsets.UTF_8)
                os.write(input, 0, input.size)
            }

            if (conn.responseCode == 200) {
                failedKeys.remove(apiKey)
                val responseText = conn.inputStream.bufferedReader().use { it.readText() }
                val root = JSONObject(responseText)
                val candidates = root.getJSONArray("candidates")
                if (candidates.length() > 0) {
                    val content = candidates.getJSONObject(0).getJSONObject("content")
                    val parts = content.getJSONArray("parts")
                    if (parts.length() > 0) {
                        var rawText = parts.getJSONObject(0).getString("text").trim()
                        if (rawText.startsWith("```")) {
                            rawText = rawText.substringAfter("```json").substringAfter("```").substringBeforeLast("```").trim()
                        }
                        return rawText
                    }
                }
            } else {
                failedKeys.add(apiKey)
            }
        } catch (e: Exception) {
            failedKeys.add(apiKey)
            e.printStackTrace()
        }
        return null
    }

    private fun bitmapToBase64(bitmap: Bitmap): String {
        val byteArrayOutputStream = ByteArrayOutputStream()
        bitmap.compress(Bitmap.CompressFormat.JPEG, 80, byteArrayOutputStream)
        val byteArray = byteArrayOutputStream.toByteArray()
        return Base64.encodeToString(byteArray, Base64.NO_WRAP)
    }

    data class MedicineResponse(
        val name: String,
        val activeIngredient: String,
        val indication: String,
        val usageInstructions: String,
        val sideEffects: String,
        val suitabilityWarning: String? = null
    )

    data class ExtractedMedication(
        val name: String,
        val dosage: String,
        val frequency: String,
        val disease: String
    )

    data class ExtractedMedicationList(
        val medications: List<ExtractedMedication>
    )
}
