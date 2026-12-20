package com.example.data.ai

import android.content.Context
import android.util.Log
import com.example.BuildConfig
import com.example.data.db.*
import com.example.data.repository.QuantumRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.*
import java.util.concurrent.TimeUnit

data class AgentMessage(
    val id: String = UUID.randomUUID().toString(),
    val text: String,
    val isUser: Boolean,
    val timestamp: String = SimpleDateFormat("hh:mm a", Locale.getDefault()).format(Date()),
    val actionExecuted: String? = null,
    val isSuccess: Boolean = true
)

sealed class AgentActionResult {
    data class Success(val message: String, val badge: String) : AgentActionResult()
    data class Error(val error: String) : AgentActionResult()
    data class Info(val response: String) : AgentActionResult()
}

class QuantumAiAgentService(
    private val repository: QuantumRepository,
    private val context: Context
) {
    private val client = OkHttpClient.Builder()
        .connectTimeout(60, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .writeTimeout(60, TimeUnit.SECONDS)
        .build()

    private val jsonMediaType = "application/json; charset=utf-8".toMediaType()

    suspend fun processUserPrompt(
        prompt: String,
        isHindi: Boolean,
        onActionExecuted: (suspend (String) -> Unit)? = null
    ): AgentActionResult = withContext(Dispatchers.IO) {
        val trimmed = prompt.trim()
        if (trimmed.isBlank()) {
            return@withContext AgentActionResult.Error(if (isHindi) "कृपया कुछ निर्देश लिखें या बोलें।" else "Please enter or speak a command.")
        }

        // Try Gemini 3.5 Flash Model first if API key is present
        val apiKey = try {
            BuildConfig.GEMINI_API_KEY
        } catch (_: Exception) {
            ""
        }

        if (apiKey.isNotBlank() && apiKey != "MY_GEMINI_API_KEY") {
            try {
                val geminiResult = callGeminiAgent(trimmed, apiKey, isHindi)
                if (geminiResult != null) {
                    val executionResult = executeAgentPlan(geminiResult, isHindi, onActionExecuted)
                    return@withContext executionResult
                }
            } catch (e: Exception) {
                Log.e("QuantumAiAgent", "Gemini API error, falling back to local NLP engine", e)
            }
        }

        // Fallback to high-accuracy Local NLP & Intent Rule Engine
        return@withContext executeLocalNlpEngine(trimmed, isHindi, onActionExecuted)
    }

    private suspend fun callGeminiAgent(userPrompt: String, apiKey: String, isHindi: Boolean): JSONObject? {
        val currentMembers = repository.getAllMembersDirect()
        val membersSummary = currentMembers.take(20).joinToString(", ") { "${it.memberId}: ${it.name} (${it.mobile})" }
        val assets = repository.getAllAssetsDirect().joinToString(", ") { "${it.assetName}: ₹${it.livePrice}" }

        val systemPrompt = """
            You are the autonomous AI Admin Agent for 'Quantum Investment / Qurratulain Committee App'.
            The user wants you to make direct changes, perform CRUD operations, query data, or update records in the app database.
            
            Current App Context:
            - Members in DB: $membersSummary (Total: ${currentMembers.size})
            - Assets in DB: $assets
            
            You must output STRICT JSON ONLY in the following format:
            {
               "action": "<one of: add_member | update_member | delete_member | record_payment | declare_winner | post_announcement | update_asset | record_sip | query_summary | general_reply>",
               "parameters": {
                   // fields for the action
               },
               "reply": "<friendly concise explanation of what was changed or answered in ${if (isHindi) "Hindi" else "English"}>"
            }
            
            Action parameters guide:
            - add_member: { "name": string, "mobile": string, "sponsorId": string?, "memberId": string? }
            - update_member: { "memberId": string, "name": string?, "mobile": string?, "status": string? }
            - delete_member: { "memberId": string }
            - record_payment: { "memberId": string, "monthNumber": number?, "amount": number?, "status": "Paid" | "Pending", "remarks": string? }
            - declare_winner: { "memberId": string, "name": string?, "monthName": string?, "prizeAmount": string? }
            - post_announcement: { "title": string, "message": string, "category": string? }
            - update_asset: { "assetName": string, "livePrice": number, "category": string? }
            - record_sip: { "memberId": string, "assetName": string, "type": "BUY" | "SELL", "amount": number, "units": number? }
            - query_summary: { "type": "totals" | "dues" | "members" | "winners" | "assets" }
            - general_reply: { "text": string }
        """.trimIndent()

        val requestJson = JSONObject().apply {
            put("contents", JSONArray().apply {
                put(JSONObject().apply {
                    put("parts", JSONArray().apply {
                        put(JSONObject().put("text", userPrompt))
                    })
                })
            })
            put("systemInstruction", JSONObject().apply {
                put("parts", JSONArray().apply {
                    put(JSONObject().put("text", systemPrompt))
                })
            })
            put("generationConfig", JSONObject().apply {
                put("responseMimeType", "application/json")
                put("temperature", 0.2)
            })
        }

        val url = "https://generativelanguage.googleapis.com/v1beta/models/gemini-3.5-flash:generateContent?key=$apiKey"
        val request = Request.Builder()
            .url(url)
            .post(requestJson.toString().toRequestBody(jsonMediaType))
            .build()

        val response = client.newCall(request).execute()
        val responseBody = response.body?.string() ?: return null
        
        if (!response.isSuccessful) {
            Log.e("QuantumAiAgent", "Gemini response error: $responseBody")
            return null
        }

        val responseJson = JSONObject(responseBody)
        val candidates = responseJson.optJSONArray("candidates") ?: return null
        if (candidates.length() == 0) return null
        val firstCand = candidates.getJSONObject(0)
        val content = firstCand.optJSONObject("content") ?: return null
        val parts = content.optJSONArray("parts") ?: return null
        if (parts.length() == 0) return null
        val rawText = parts.getJSONObject(0).optString("text", "")
        
        return try {
            JSONObject(rawText)
        } catch (_: Exception) {
            null
        }
    }

    private suspend fun executeAgentPlan(
        json: JSONObject,
        isHindi: Boolean,
        onActionExecuted: (suspend (String) -> Unit)?
    ): AgentActionResult {
        val action = json.optString("action", "general_reply")
        val params = json.optJSONObject("parameters") ?: JSONObject()
        val reply = json.optString("reply", "")

        return when (action) {
            "add_member" -> {
                val name = params.optString("name", "New Member").trim()
                val mobile = params.optString("mobile", "").trim()
                val sponsorId = params.optString("sponsorId", "").trim().ifBlank { null }
                val customId = params.optString("memberId", "").trim().ifBlank { null }

                try {
                    val generatedPin = params.optString("passwordPin").ifBlank { (100000 + java.security.SecureRandom().nextInt(900000)).toString() }
                    val memberId = repository.registerMember(
                        name = name,
                        mobile = mobile,
                        sponsorId = sponsorId,
                        passwordPin = generatedPin,
                        customMemberId = customId
                    )
                    onActionExecuted?.invoke("Added Member $name ($memberId)")
                    val msg = if (isHindi) "✅ सदस्य सफलतापूर्वक जोड़ा गया: $name (आईडी: $memberId)\nअस्थायी PIN: $generatedPin\n$reply"
                              else "✅ Member added successfully: $name (ID: $memberId)\nTemporary PIN: $generatedPin\n$reply"
                    AgentActionResult.Success(msg, "➕ Member Added: $memberId")
                } catch (e: Exception) {
                    AgentActionResult.Error("Failed to add member: ${e.message}")
                }
            }

            "update_member" -> {
                val memberId = params.optString("memberId", "").trim()
                val existing = repository.getMemberDirect(memberId)
                if (existing == null) {
                    AgentActionResult.Error("Member ID $memberId not found.")
                } else {
                    val name = params.optString("name", existing.name).trim()
                    val mobile = params.optString("mobile", existing.mobile).trim()
                    val status = params.optString("status", existing.status).trim()
                    val updated = existing.copy(name = name, mobile = mobile, status = status)
                    repository.updateMember(updated)
                    onActionExecuted?.invoke("Updated Member $memberId")
                    AgentActionResult.Success(
                        if (isHindi) "✅ सदस्य $memberId का विवरण अपडेट कर दिया गया!\n$reply"
                        else "✅ Member $memberId details updated successfully!\n$reply",
                        "✏️ Member Updated: $memberId"
                    )
                }
            }

            "delete_member" -> {
                val memberId = params.optString("memberId", "").trim()
                if (memberId.isNotBlank()) {
                    repository.deleteMember(memberId)
                    onActionExecuted?.invoke("Deleted Member $memberId")
                    AgentActionResult.Success(
                        if (isHindi) "🗑️ सदस्य $memberId और उसके सभी रिकॉर्ड हटा दिए गए।"
                        else "🗑️ Member $memberId and associated records deleted.",
                        "🗑️ Member Deleted: $memberId"
                    )
                } else {
                    AgentActionResult.Error("Member ID missing.")
                }
            }

            "record_payment" -> {
                val memberId = params.optString("memberId", "").trim()
                val monthNum = params.optInt("monthNumber", 0)
                val status = params.optString("status", "Paid")
                val remarks = params.optString("remarks", "AI Agent Payment Record")
                val today = SimpleDateFormat("dd-MM-yyyy", Locale.getDefault()).format(Date())

                val installments = repository.getAllInstallmentsDirect().filter { it.memberId.equals(memberId, ignoreCase = true) }
                val targetInst = if (monthNum > 0) {
                    installments.find { it.monthNumber == monthNum }
                } else {
                    installments.find { it.status == "Pending" } ?: installments.firstOrNull()
                }

                if (targetInst != null) {
                    val updated = targetInst.copy(
                        status = status,
                        paymentDate = if (status == "Paid") today else null,
                        transactionNumber = if (status == "Paid") "AI_${System.currentTimeMillis().toString().takeLast(6)}" else null,
                        remarks = remarks
                    )
                    repository.updateInstallment(updated)
                    onActionExecuted?.invoke("Updated Installment Month #${targetInst.monthNumber} for $memberId")
                    AgentActionResult.Success(
                        if (isHindi) "✅ सदस्य $memberId के माह #${targetInst.monthNumber} का भुगतान '$status' दर्ज किया गया!\n$reply"
                        else "✅ Recorded payment for member $memberId (Month #${targetInst.monthNumber}) as '$status'!\n$reply",
                        "💰 Payment Recorded: $memberId (M#${targetInst.monthNumber})"
                    )
                } else {
                    AgentActionResult.Error("No matching installment found for member $memberId.")
                }
            }

            "update_asset" -> {
                val assetName = params.optString("assetName", "Gold 24K").trim()
                val price = params.optDouble("livePrice", 75000.0)
                val category = params.optString("category", "Precious Metals").trim()
                val today = SimpleDateFormat("dd-MM-yyyy hh:mm a", Locale.getDefault()).format(Date())

                val existingAssets = repository.getAllAssetsDirect()
                val existing = existingAssets.find { it.assetName.contains(assetName, ignoreCase = true) }
                
                val assetId = existing?.assetId ?: "AST_${System.currentTimeMillis()}"
                val assetToSave = AssetEntity(
                    assetId = assetId,
                    assetName = existing?.assetName ?: assetName,
                    category = category,
                    livePrice = price,
                    googleFinanceFormula = existing?.googleFinanceFormula ?: "=GOOGLEFINANCE(\"CURRENCY:XAUINR\")",
                    tickerSymbol = existing?.tickerSymbol ?: "GOLD",
                    lastUpdated = today
                )
                repository.insertAsset(assetToSave)
                onActionExecuted?.invoke("Updated Asset $assetName Price to ₹$price")
                AgentActionResult.Success(
                    if (isHindi) "📈 एसेट '$assetName' का भाव ₹$price अपडेट कर दिया गया!\n$reply"
                    else "📈 Asset '$assetName' price updated to ₹$price successfully!\n$reply",
                    "📈 Asset Updated: ₹$price"
                )
            }

            "post_announcement" -> {
                val title = params.optString("title", "समिति सूचना").trim()
                val message = params.optString("message", "").trim()
                val category = params.optString("category", "Notice").trim()
                val today = SimpleDateFormat("dd-MM-yyyy", Locale.getDefault()).format(Date())

                saveAnnouncementLocally(title, message, category, today)
                onActionExecuted?.invoke("Posted Announcement '$title'")
                AgentActionResult.Success(
                    if (isHindi) "📢 नई सूचना प्रकाशित की गई: '$title'\n$reply"
                    else "📢 New Announcement posted: '$title'\n$reply",
                    "📢 Notice Posted"
                )
            }

            "query_summary" -> {
                val members = repository.getAllMembersDirect()
                val installments = repository.getAllInstallmentsDirect()
                val paidInst = installments.filter { it.status == "Paid" }
                val pendingInst = installments.filter { it.status == "Pending" }
                val totalCollected = paidInst.sumOf { it.amount }
                val totalPending = pendingInst.sumOf { it.amount }
                val assets = repository.getAllAssetsDirect()

                val summaryText = if (isHindi) """
                    📊 **समिति की वित्तीय समरी (Financial Summary)**:
                    • कुल सदस्य: ${members.size}
                    • कुल जमा राशि (Collected): ₹${totalCollected.toInt()}
                    • कुल बकाया किश्तें (Pending): ₹${totalPending.toInt()} (${pendingInst.size} किश्तें)
                    • कुल एसेट्स: ${assets.size}
                    
                    $reply
                """.trimIndent() else """
                    📊 **Committee Financial Summary**:
                    • Total Members: ${members.size}
                    • Total Collected: ₹${totalCollected.toInt()}
                    • Total Pending Dues: ₹${totalPending.toInt()} (${pendingInst.size} installments)
                    • Tracked Assets: ${assets.size}
                    
                    $reply
                """.trimIndent()

                AgentActionResult.Info(summaryText)
            }

            else -> {
                AgentActionResult.Info(reply.ifBlank {
                    if (isHindi) "मैं आपकी समिति का एआई एजेंट हूँ। आप सदस्य जोड़ने, किश्त पेड करने, विनर घोषित करने, एसेट या नोटिस बदलने का निर्देश दे सकते हैं।"
                    else "I am your committee AI Agent. You can ask me to add members, mark payments, declare winners, update assets, or post announcements directly."
                })
            }
        }
    }

    // High-Accuracy Offline / Local NLP Rule Engine
    private suspend fun executeLocalNlpEngine(
        prompt: String,
        isHindi: Boolean,
        onActionExecuted: (suspend (String) -> Unit)?
    ): AgentActionResult {
        val lower = prompt.lowercase(Locale.getDefault())

        // 1. ADD MEMBER: e.g. "नया मेंबर जोड़ो राम 9876543210", "add member John 9876543210", "सदस्य QI1008 मोहन जोड़ो"
        if (lower.contains("add member") || lower.contains("नया सदस्य") || lower.contains("नया मेंबर") || lower.contains("सदस्य जोड़ो") || lower.contains("member add")) {
            val phoneRegex = Regex("""\b[6-9]\d{9}\b""")
            val mobile = phoneRegex.find(prompt)?.value ?: ""
            val idRegex = Regex("""QI\d+""", RegexOption.IGNORE_CASE)
            val customId = idRegex.find(prompt)?.value?.uppercase()

            // Extract Name: remove keywords and phone
            var name = prompt
                .replace(Regex("""(?i)add|member|नया|सदस्य|मेंबर|जोड़ो|करो|please|id|mobile|फोन|मोबाइल|qi\d+"""), "")
                .replace(phoneRegex, "")
                .trim()
            if (name.isBlank()) name = "Member ${System.currentTimeMillis().toString().takeLast(4)}"

            return try {
                val generatedPin = (100000 + java.security.SecureRandom().nextInt(900000)).toString()
                val memberId = repository.registerMember(
                    name = name,
                    mobile = mobile,
                    sponsorId = null,
                    passwordPin = generatedPin,
                    customMemberId = customId
                )
                onActionExecuted?.invoke("Added Member $name ($memberId)")
                AgentActionResult.Success(
                    if (isHindi) "✅ नया सदस्य सफलतापूर्वक जोड़ा गया!\n• नाम: $name\n• आईडी: $memberId\n• अस्थायी PIN: $generatedPin\n• मोबाइल: ${mobile.ifBlank { "N/A" }}\n• 24 माह का ₹500 प्लान #1 स्वतः सक्रिय हो गया।"
                    else "✅ Member added successfully!\n• Name: $name\n• ID: $memberId\n• Temporary PIN: $generatedPin\n• Mobile: ${mobile.ifBlank { "N/A" }}\n• 24-Month ₹500 Plan #1 activated.",
                    "➕ Member Added: $memberId"
                )
            } catch (e: Exception) {
                AgentActionResult.Error("Error: ${e.message}")
            }
        }

        // 2. RECORD / MARK PAYMENT PAID: e.g. "QI1001 का माह 2 पेड करो", "mark paid QI1002", "किस्त जमा करो"
        if (lower.contains("paid") || lower.contains("पेड") || lower.contains("भुगतान") || lower.contains("जमा") || lower.contains("किस्त") || lower.contains("installment")) {
            val idRegex = Regex("""QI\d+""", RegexOption.IGNORE_CASE)
            val memberId = idRegex.find(prompt)?.value?.uppercase()

            val monthRegex = Regex("""(?:month|माह|महीना|m)\s*#?\s*(\d+)""", RegexOption.IGNORE_CASE)
            val monthNum = monthRegex.find(prompt)?.groupValues?.getOrNull(1)?.toIntOrNull()

            if (memberId != null) {
                val installments = repository.getAllInstallmentsDirect().filter { it.memberId.equals(memberId, ignoreCase = true) }
                val target = if (monthNum != null) {
                    installments.find { it.monthNumber == monthNum }
                } else {
                    installments.find { it.status == "Pending" } ?: installments.firstOrNull()
                }

                if (target != null) {
                    val today = SimpleDateFormat("dd-MM-yyyy", Locale.getDefault()).format(Date())
                    val updated = target.copy(
                        status = "Paid",
                        paymentDate = today,
                        transactionNumber = "AI_${System.currentTimeMillis().toString().takeLast(6)}",
                        remarks = "Marked Paid via AI Agent"
                    )
                    repository.updateInstallment(updated)
                    onActionExecuted?.invoke("Marked Installment M#${target.monthNumber} for $memberId as Paid")
                    return AgentActionResult.Success(
                        if (isHindi) "✅ सदस्य $memberId का माह #${target.monthNumber} (₹${target.amount.toInt()}) 'Paid' मार्क कर दिया गया!"
                        else "✅ Marked Installment #${target.monthNumber} (₹${target.amount.toInt()}) as 'Paid' for member $memberId!",
                        "💰 Payment Recorded: $memberId"
                    )
                }
            }
        }

        // 3. UPDATE ASSET / GOLD / SILVER PRICE: e.g. "गोल्ड का भाव 78500 करो", "gold price 78500", "सिल्वर 92000"
        if (lower.contains("gold") || lower.contains("silver") || lower.contains("गोल्ड") || lower.contains("सोना") || lower.contains("चांदी") || lower.contains("asset") || lower.contains("भाव") || lower.contains("रेट")) {
            val priceRegex = Regex("""\b\d{4,6}\b""")
            val price = priceRegex.find(prompt)?.value?.toDoubleOrNull()
            val assetName = when {
                lower.contains("silver") || lower.contains("चांदी") -> "Silver 999"
                lower.contains("fund") || lower.contains("फंड") -> "Mutual Fund Bluechip"
                else -> "Gold 24K"
            }

            if (price != null && price > 0) {
                val today = SimpleDateFormat("dd-MM-yyyy hh:mm a", Locale.getDefault()).format(Date())
                val existing = repository.getAllAssetsDirect().find { it.assetName.contains(assetName, ignoreCase = true) }
                val assetToSave = AssetEntity(
                    assetId = existing?.assetId ?: "AST_${System.currentTimeMillis()}",
                    assetName = existing?.assetName ?: assetName,
                    category = "Precious Metals",
                    livePrice = price,
                    googleFinanceFormula = existing?.googleFinanceFormula ?: "=GOOGLEFINANCE(\"CURRENCY:XAUINR\")",
                    tickerSymbol = existing?.tickerSymbol ?: "GOLD",
                    lastUpdated = today
                )
                repository.insertAsset(assetToSave)
                onActionExecuted?.invoke("Updated $assetName Price to ₹$price")
                return AgentActionResult.Success(
                    if (isHindi) "📈 $assetName का लाइव भाव ₹${price.toInt()} अपडेट कर दिया गया!"
                    else "📈 Updated $assetName live price to ₹${price.toInt()}!",
                    "📈 Asset Updated: ₹${price.toInt()}"
                )
            }
        }

        // 4. POST ANNOUNCEMENT / NOTICE: e.g. "नोटिस डालो रविवार को मीटिंग है", "announcement meeting tomorrow"
        if (lower.contains("notice") || lower.contains("नोटिस") || lower.contains("सूचना") || lower.contains("announcement") || lower.contains("घोषणा")) {
            val cleanMessage = prompt
                .replace(Regex("""(?i)notice|नोटिस|सूचना|announcement|डालो|करो|पोस्ट|लिखो|जारी"""), "")
                .trim()
            val today = SimpleDateFormat("dd-MM-yyyy", Locale.getDefault()).format(Date())
            val title = if (isHindi) "समिति महत्वपूर्ण सूचना" else "Committee Notice"
            val textMsg = cleanMessage.ifBlank { "समिति की आगामी गतिविधि से संबंधित सूचना।" }

            saveAnnouncementLocally(title, textMsg, "Notice", today)
            onActionExecuted?.invoke("Posted Notice '$title'")
            return AgentActionResult.Success(
                if (isHindi) "📢 नई सूचना ऐप में प्रकाशित कर दी गई है!\n\"$textMsg\""
                else "📢 Notice published in the app successfully!\n\"$textMsg\"",
                "📢 Notice Published"
            )
        }

        // 5. QUERY TOTALS / SUMMARY: e.g. "कुल कितना कलेक्शन है", "pending dues", "summary", "कितना बकाया है"
        if (lower.contains("summary") || lower.contains("collection") || lower.contains("कलेक्शन") || lower.contains("बकाया") || lower.contains("कुल") || lower.contains("total") || lower.contains("हिसाब")) {
            val members = repository.getAllMembersDirect()
            val installments = repository.getAllInstallmentsDirect()
            val paid = installments.filter { it.status == "Paid" }
            val pending = installments.filter { it.status == "Pending" }
            val totalPaid = paid.sumOf { it.amount }
            val totalPending = pending.sumOf { it.amount }
            val assets = repository.getAllAssetsDirect()

            val text = if (isHindi) """
                📊 **समिति वित्तीय स्थिति रिपोर्ट (Live Database Snapshot)**:
                • कुल सक्रिय सदस्य: ${members.size}
                • कुल जमा किश्तें (Collected): ₹${totalPaid.toInt()} (${paid.size} किश्तें)
                • कुल बकाया किश्तें (Pending): ₹${totalPending.toInt()} (${pending.size} किश्तें)
                • कुल ट्रैक किए गए एसेट्स: ${assets.size}
                
                💡 *टिप: आप किसी भी सदस्य का नाम, आईडी बोलकर उसका पेमेंट पेड करने या नया मेंबर जोड़ने का निर्देश दे सकते हैं।*
            """.trimIndent() else """
                📊 **Committee Financial Status (Live Room SQLite)**:
                • Active Members: ${members.size}
                • Total Collected: ₹${totalPaid.toInt()} (${paid.size} installments)
                • Pending Dues: ₹${totalPending.toInt()} (${pending.size} installments)
                • Tracked Assets: ${assets.size}
                
                💡 *Tip: You can ask to add members, mark payments, update asset prices, or post notices in natural Hindi or English.*
            """.trimIndent()

            return AgentActionResult.Info(text)
        }

        // General fallback
        return AgentActionResult.Info(
            if (isHindi) """
                🤖 **समिति एआई एजेंट तैयार है!**
                
                आपको अब कोई भी गूगल ऐप्स स्क्रिप्ट बदलने की ज़रूरत नहीं है। आप सीधे मुझसे ऐप में बदलाव करवा सकते हैं:
                
                1. ➕ **नया सदस्य जोड़ें**: "नया सदस्य अमरेश मोबाइल 9876543210 जोड़ो"
                2. 💰 **किस्त पेड करें**: "QI1001 का माह 2 का किस्त जमा करो"
                3. 📈 **एसेट भाव अपडेट**: "गोल्ड का रेट 78500 करो"
                4. 📢 **सूचना / नोटिस**: "नोटिस डालो कि कल रात 8 बजे लकी ड्रॉ खुलेगा"
                5. 📊 **कलेक्शन व बकाया**: "कुल कितना कलेक्शन और बकाया है?"
            """.trimIndent() else """
                🤖 **Committee AI Agent is Ready!**
                
                You no longer need to edit or change external scripts. I can directly modify your app database:
                
                1. ➕ **Add Member**: "Add member Ramesh mobile 9876543210"
                2. 💰 **Mark Payment**: "Mark Month 2 as Paid for QI1001"
                3. 📈 **Update Asset**: "Set Gold price to 78500"
                4. 📢 **Post Notice**: "Notice: Meeting tomorrow at 8 PM"
                5. 📊 **Summary**: "What is the total collection and pending dues?"
            """.trimIndent()
        )
    }

    private fun saveAnnouncementLocally(title: String, message: String, category: String, date: String) {
        try {
            val prefs = context.getSharedPreferences("announcement_prefs", Context.MODE_PRIVATE)
            val jsonStr = prefs.getString("all_announcements_json", null)
            val arr = if (!jsonStr.isNullOrBlank()) JSONArray(jsonStr) else JSONArray()

            val newObj = JSONObject().apply {
                put("id", "ANN_${System.currentTimeMillis()}")
                put("title", title)
                put("message", message)
                put("datePosted", date)
                put("category", category)
                put("isActive", true)
                put("mustAcknowledgeOnLogin", false)
                put("author", "Admin AI Agent")
            }

            val newArr = JSONArray().apply {
                put(newObj)
                for (i in 0 until arr.length()) {
                    put(arr.getJSONObject(i))
                }
            }

            prefs.edit().putString("all_announcements_json", newArr.toString()).apply()
        } catch (e: Exception) {
            Log.e("QuantumAiAgent", "Error saving announcement locally", e)
        }
    }

    private fun saveWinnerLocally(memberId: String, name: String, monthName: String, prizeAmount: String, remarks: String) {
        try {
            val prefs = context.getSharedPreferences("winner_prefs", Context.MODE_PRIVATE)
            val editor = prefs.edit()
            val today = SimpleDateFormat("dd-MM-yyyy", Locale.getDefault()).format(Date())

            editor.putString("winner_member_id", memberId)
            editor.putString("winner_name", name)
            editor.putString("winner_month", monthName)
            editor.putString("winner_prize", prizeAmount)
            editor.putString("winner_date", today)
            editor.putString("winner_remarks", remarks)

            val jsonStr = prefs.getString("all_winners_json", null)
            val arr = if (!jsonStr.isNullOrBlank()) JSONArray(jsonStr) else JSONArray()
            val newObj = JSONObject().apply {
                put("memberId", memberId)
                put("name", name)
                put("monthName", monthName)
                put("prizeAmount", prizeAmount)
                put("dateAnnounced", today)
                put("remarks", remarks)
            }
            val newArr = JSONArray().apply {
                put(newObj)
                for (i in 0 until arr.length()) {
                    put(arr.getJSONObject(i))
                }
            }
            editor.putString("all_winners_json", newArr.toString())
            editor.apply()
        } catch (e: Exception) {
            Log.e("QuantumAiAgent", "Error saving winner locally", e)
        }
    }
}

