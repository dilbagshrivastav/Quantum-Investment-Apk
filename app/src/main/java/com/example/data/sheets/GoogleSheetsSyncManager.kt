package com.example.data.sheets

import android.util.Log
import com.example.data.db.InstallmentEntity
import com.example.data.db.MemberEntity
import com.example.data.db.PlanEntity
import com.example.data.models.MemberSheetModel
import com.example.data.models.PaymentSheetModel
import com.example.data.models.PlanSheetModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.TimeUnit

sealed class SyncResult {
    data class Success(val message: String, val syncedCount: Int) : SyncResult()
    data class Error(val errorMessage: String) : SyncResult()
}

class GoogleSheetsSyncManager {

    private val TAG = "GoogleSheetsSync"

    private val client = OkHttpClient.Builder()
        .connectTimeout(30, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .writeTimeout(30, TimeUnit.SECONDS)
        .followRedirects(true)
        .followSslRedirects(true)
        .build()

    // Mapping extension functions to convert Room entities into type-safe Sheet data models
    fun MemberEntity.toSheetModel(): MemberSheetModel = MemberSheetModel(
        memberId = memberId,
        name = name,
        mobile = mobile,
        sponsorId = sponsorId,
        joiningDate = joiningDate,
        passwordPin = passwordPin,
        status = status,
        photoUri = photoUri
    )

    fun PlanEntity.toSheetModel(): PlanSheetModel = PlanSheetModel(
        planId = planId,
        memberId = memberId,
        planNumber = planNumber,
        monthlyAmount = monthlyAmount,
        durationMonths = durationMonths,
        startDate = startDate,
        expectedCompletionDate = expectedCompletionDate,
        status = status
    )

    fun InstallmentEntity.toSheetModel(): PaymentSheetModel = PaymentSheetModel(
        installmentId = installmentId,
        planId = planId,
        memberId = memberId,
        monthNumber = monthNumber,
        dueDate = dueDate,
        amount = amount,
        status = status,
        paymentDate = paymentDate,
        transactionNumber = transactionNumber,
        remarks = remarks
    )

    suspend fun initializeAllSheetsOnServer(
        webAppUrl: String
    ): SyncResult = withContext(Dispatchers.IO) {
        val urlValidation = validateWebAppUrl(webAppUrl)
        if (urlValidation != null) {
            return@withContext SyncResult.Error(urlValidation)
        }

        try {
            val fullUrl = "${webAppUrl.trim()}?action=initAllSheets"
            val request = Request.Builder().url(fullUrl).get().build()
            var response = client.newCall(request).execute()

            if (response.code in 300..399) {
                val redirectUrl = response.header("Location")
                if (!redirectUrl.isNullOrBlank()) {
                    response = client.newCall(Request.Builder().url(redirectUrl).get().build()).execute()
                }
            }

            val responseBody = response.body?.string() ?: ""
            if (responseBody.contains("<html", ignoreCase = true) || responseBody.contains("<!DOCTYPE", ignoreCase = true)) {
                return@withContext SyncResult.Error("Apps Script needs 'Who has access: Anyone'. Please re-deploy web app.")
            }

            if (response.isSuccessful || response.code == 200) {
                try {
                    val json = JSONObject(responseBody)
                    if (json.optString("status") == "ERROR") {
                        return@withContext SyncResult.Error(json.optString("message", "Error initializing sheets"))
                    }
                } catch (_: Exception) {}
                SyncResult.Success("All 7 sheets verified and created in Google Spreadsheet!", 7)
            } else {
                SyncResult.Error("HTTP ${response.code}: $responseBody")
            }
        } catch (e: Exception) {
            SyncResult.Error(e.localizedMessage ?: "Failed to connect to Google Apps Script")
        }
    }

    suspend fun fetchPaymentRecordsFromSheet(
        webAppUrl: String
    ): Result<List<PaymentSheetModel>> = withContext(Dispatchers.IO) {
        val urlValidation = validateWebAppUrl(webAppUrl)
        if (urlValidation != null) {
            Log.e(TAG, "fetchPaymentRecordsFromSheet: $urlValidation")
            return@withContext Result.failure(Exception(urlValidation))
        }

        try {
            val fullUrl = "${webAppUrl.trim()}?action=getPayments"
            Log.d(TAG, "GET request to Apps Script: $fullUrl")

            val request = Request.Builder()
                .url(fullUrl)
                .get()
                .build()

            var response = client.newCall(request).execute()
            Log.d(TAG, "HTTP Response code: ${response.code}, message: ${response.message}")

            if (response.code in 300..399) {
                val redirectUrl = response.header("Location")
                if (!redirectUrl.isNullOrBlank()) {
                    Log.d(TAG, "Following redirect to: $redirectUrl")
                    val redirectRequest = Request.Builder().url(redirectUrl).get().build()
                    response = client.newCall(redirectRequest).execute()
                    Log.d(TAG, "Redirected HTTP Response code: ${response.code}")
                }
            }

            val responseBody = response.body?.string() ?: ""
            Log.d(TAG, "Response Body: $responseBody")

            if (responseBody.contains("<html", ignoreCase = true) || responseBody.contains("<!DOCTYPE", ignoreCase = true)) {
                val cleanErr = "Sheet URL returned HTML error page (HTTP ${response.code})."
                Log.e(TAG, cleanErr)
                return@withContext Result.failure(Exception(cleanErr))
            }

            if (response.isSuccessful && responseBody.isNotBlank()) {
                val json = JSONObject(responseBody)
                if (json.optString("status") == "ERROR") {
                    val errMsg = json.optString("message", "Apps Script returned error status")
                    Log.e(TAG, "Apps Script Error: $errMsg")
                    return@withContext Result.failure(Exception(errMsg))
                }

                val paymentsArray = json.optJSONArray("payments") 
                    ?: json.optJSONArray("installments")

                if (paymentsArray != null) {
                    val resultList = mutableListOf<PaymentSheetModel>()
                    for (i in 0 until paymentsArray.length()) {
                        val item = paymentsArray.getJSONObject(i)
                        resultList.add(
                            PaymentSheetModel(
                                installmentId = item.optLong("installmentId", (i + 1).toLong()),
                                planId = item.optLong("planId", 1L),
                                memberId = item.optString("memberId", "QI1001"),
                                monthNumber = item.optInt("monthNumber", 1),
                                dueDate = item.optString("dueDate", ""),
                                amount = item.optDouble("amount", 500.0),
                                status = item.optString("status", "Pending"),
                                paymentDate = item.optString("paymentDate").ifBlank { null },
                                transactionNumber = item.optString("transactionNumber").ifBlank { null },
                                remarks = item.optString("remarks").ifBlank { null }
                            )
                        )
                    }
                    Log.d(TAG, "Successfully parsed ${resultList.size} payment records from Google Sheet")
                    return@withContext Result.success(resultList)
                }
            }
            val errMessage = "No payment records array returned from sheet. Response: $responseBody"
            Log.e(TAG, errMessage)
            Result.failure(Exception(errMessage))
        } catch (e: Exception) {
            Log.e(TAG, "Failed to fetch payment records from sheet", e)
            Result.failure(e)
        }
    }

    suspend fun fetchDataFromSheet(
        webAppUrl: String,
        adminSessionToken: String = ""
    ): Result<JSONObject> = withContext(Dispatchers.IO) {
        val urlValidation = validateWebAppUrl(webAppUrl)
        if (urlValidation != null) {
            return@withContext Result.failure(Exception(urlValidation))
        }

        try {
            val cleanUrl = webAppUrl.trim().trim('"', '\'', '`', ' ')
            val baseUrl = cleanUrl.trimEnd('?', '&')
            val tokenParam = java.net.URLEncoder.encode(adminSessionToken, "UTF-8")
            val fullUrl = if (baseUrl.contains("?")) "$baseUrl&action=getAllData&token=$tokenParam" else "$baseUrl?action=getAllData&token=$tokenParam"

            val getRequest = Request.Builder()
                .url(fullUrl)
                .header("User-Agent", "Mozilla/5.0 (Android; QuantumApp)")
                .header("Accept", "application/json, text/plain, */*")
                .get()
                .build()

            var response = client.newCall(getRequest).execute()
            var redirectCount = 0
            while (response.code in 300..399 && redirectCount < 6) {
                val redirectUrl = response.header("Location") ?: break
                response.close()
                val nextReq = Request.Builder()
                    .url(redirectUrl)
                    .header("User-Agent", "Mozilla/5.0 (Android; QuantumApp)")
                    .header("Accept", "application/json, text/plain, */*")
                    .get()
                    .build()
                response = client.newCall(nextReq).execute()
                redirectCount++
            }

            var responseBody = response.body?.string() ?: ""

            // Resilient check: If GET returned HTML error page or greeting without member/payment lists, try POST fallback
            val isHtml = responseBody.contains("<html", ignoreCase = true) || responseBody.contains("<!DOCTYPE", ignoreCase = true)
            val lacksData = !responseBody.contains("members", ignoreCase = true) && !responseBody.contains("payments", ignoreCase = true) && !responseBody.contains("plans", ignoreCase = true)

            if (isHtml || lacksData || !response.isSuccessful) {
                Log.d(TAG, "GET request did not return data list (code=${response.code}). Attempting POST fallback with action=getAllData")
                try {
                    val postPayload = JSONObject().apply {
                        put("action", "getAllData")
                    }
                    val reqBody = postPayload.toString().toRequestBody("application/json; charset=utf-8".toMediaType())
                    val postReq = Request.Builder()
                        .url(baseUrl)
                        .header("User-Agent", "Mozilla/5.0 (Android; QuantumApp)")
                        .header("Accept", "application/json, text/plain, */*")
                        .post(reqBody)
                        .build()

                    var postResp = client.newCall(postReq).execute()
                    var pRedirect = 0
                    while (postResp.code in 300..399 && pRedirect < 6) {
                        val loc = postResp.header("Location") ?: break
                        postResp.close()
                        val nextReq = Request.Builder()
                            .url(loc)
                            .header("User-Agent", "Mozilla/5.0 (Android; QuantumApp)")
                            .header("Accept", "application/json, text/plain, */*")
                            .get()
                            .build()
                        postResp = client.newCall(nextReq).execute()
                        pRedirect++
                    }
                    val pBody = postResp.body?.string() ?: ""
                    if (pBody.isNotBlank() && !pBody.contains("<html", ignoreCase = true)) {
                        responseBody = pBody
                        response = postResp
                    }
                } catch (pe: Exception) {
                    Log.e(TAG, "POST fallback also encountered error: ${pe.message}")
                }
            }

            if (responseBody.contains("<html", ignoreCase = true) || responseBody.contains("<!DOCTYPE", ignoreCase = true)) {
                return@withContext Result.failure(Exception("Sheet Web App returned HTML error page (HTTP ${response.code}). Please verify Web App deployment access is set to 'Anyone'."))
            }

            if (responseBody.isNotBlank()) {
                // Try extracting pure JSON if surrounded by whitespace or non-JSON wrapper
                val trimmed = responseBody.trim()
                val jsonStartIndex = trimmed.indexOf('{')
                val jsonEndIndex = trimmed.lastIndexOf('}')
                val jsonStringToParse = if (jsonStartIndex >= 0 && jsonEndIndex > jsonStartIndex) {
                    trimmed.substring(jsonStartIndex, jsonEndIndex + 1)
                } else {
                    trimmed
                }

                val json = JSONObject(jsonStringToParse)
                if (json.optString("status") == "ERROR") {
                    return@withContext Result.failure(Exception(json.optString("message", "Google Apps Script reported an error.")))
                }
                return@withContext Result.success(json)
            }
            Result.failure(Exception("Invalid or empty response from Google Sheet Web App: $responseBody"))
        } catch (e: Exception) {
            Log.e(TAG, "fetchDataFromSheet failed", e)
            Result.failure(e)
        }
    }

    suspend fun deleteSheetRecord(
        webAppUrl: String,
        adminSessionToken: String,
        recordType: String,
        recordId: String
    ): Result<String> = withContext(Dispatchers.IO) {
        if (adminSessionToken.isBlank()) return@withContext Result.failure(Exception("Administrator session expired. Please sign in again."))
        if (recordType.isBlank() || recordId.isBlank()) return@withContext Result.failure(Exception("Record type and ID are required."))
        try {
            val payload = JSONObject().apply {
                put("action", "DELETE_RECORD")
                put("sessionToken", adminSessionToken)
                put("recordType", recordType)
                put("recordId", recordId)
            }
            val request = Request.Builder().url(webAppUrl.trim())
                .header("Accept", "application/json")
                .post(payload.toString().toRequestBody("application/json; charset=utf-8".toMediaType()))
                .build()
            client.newCall(request).execute().use { response ->
                val body = response.body?.string().orEmpty()
                if (!response.isSuccessful || body.isBlank() || body.contains("<html", ignoreCase = true)) {
                    return@withContext Result.failure(Exception("Sheet deletion service unavailable (HTTP ${response.code})."))
                }
                val json = JSONObject(body)
                if (json.optString("status") != "SUCCESS") {
                    return@withContext Result.failure(Exception(json.optString("message", "Sheet deletion failed.")))
                }
                Result.success(json.optString("message", "Record deleted from Google Sheet."))
            }
        } catch (e: Exception) {
            Log.e(TAG, "Sheet record deletion failed", e)
            Result.failure(e)
        }
    }

    suspend fun deleteMember(
        webAppUrl: String,
        adminSessionToken: String,
        memberId: String
    ): Result<String> = withContext(Dispatchers.IO) {
        val urlValidation = validateWebAppUrl(webAppUrl)
        if (urlValidation != null) return@withContext Result.failure(Exception(urlValidation))
        if (adminSessionToken.isBlank()) return@withContext Result.failure(Exception("Administrator session expired. Please sign in again."))
        if (memberId.isBlank()) return@withContext Result.failure(Exception("Member ID is required."))
        try {
            val payload = JSONObject().apply {
                put("action", "DELETE_MEMBER")
                put("sessionToken", adminSessionToken)
                put("memberId", memberId.trim())
            }
            val request = Request.Builder().url(webAppUrl.trim())
                .header("Accept", "application/json")
                .post(payload.toString().toRequestBody("application/json; charset=utf-8".toMediaType()))
                .build()
            client.newCall(request).execute().use { response ->
                val body = response.body?.string().orEmpty()
                if (!response.isSuccessful || body.isBlank() || body.contains("<html", ignoreCase = true)) {
                    return@withContext Result.failure(Exception("Member deletion service unavailable (HTTP ${response.code})."))
                }
                val json = JSONObject(body)
                if (json.optString("status") != "SUCCESS") {
                    return@withContext Result.failure(Exception(json.optString("message", "Member deletion failed.")))
                }
                Result.success(json.optString("message", "Member and associated records deleted."))
            }
        } catch (e: Exception) {
            Log.e(TAG, "Member deletion failed", e)
            Result.failure(e)
        }
    }

    suspend fun changeMemberPin(
        webAppUrl: String,
        memberId: String,
        currentPin: String,
        newPin: String
    ): Result<String> = withContext(Dispatchers.IO) {
        val urlValidation = validateWebAppUrl(webAppUrl)
        if (urlValidation != null) return@withContext Result.failure(Exception(urlValidation))
        if (memberId.isBlank() || currentPin.isBlank() || newPin.trim().length < 4) {
            return@withContext Result.failure(Exception("Member ID, current PIN and new PIN (4+ characters) are required."))
        }
        try {
            val payload = JSONObject().apply {
                put("action", "CHANGE_MEMBER_PIN")
                put("memberId", memberId.trim())
                put("currentPin", currentPin.trim())
                put("newPin", newPin.trim())
            }
            val request = Request.Builder().url(webAppUrl.trim())
                .header("Accept", "application/json")
                .post(payload.toString().toRequestBody("application/json; charset=utf-8".toMediaType()))
                .build()
            client.newCall(request).execute().use { response ->
                val body = response.body?.string().orEmpty()
                if (!response.isSuccessful || body.isBlank() || body.contains("<html", ignoreCase = true)) {
                    return@withContext Result.failure(Exception("PIN service unavailable (HTTP ${response.code})."))
                }
                val json = JSONObject(body)
                if (json.optString("status") != "SUCCESS") {
                    return@withContext Result.failure(Exception(json.optString("message", "PIN update failed.")))
                }
                Result.success(json.optString("message", "PIN updated."))
            }
        } catch (e: Exception) {
            Log.e(TAG, "Member PIN change failed", e)
            Result.failure(e)
        }
    }

    suspend fun authenticateAdmin(webAppUrl: String, username: String, password: String): Result<JSONObject> = withContext(Dispatchers.IO) {
        val urlValidation = validateWebAppUrl(webAppUrl)
        if (urlValidation != null) return@withContext Result.failure(Exception(urlValidation))
        if (username.isBlank() || password.isBlank()) return@withContext Result.failure(Exception("Admin username and password are required."))
        try {
            val payload = JSONObject().apply {
                put("action", "AUTH_ADMIN")
                put("username", username.trim())
                put("password", password)
            }
            val request = Request.Builder().url(webAppUrl.trim())
                .header("Accept", "application/json")
                .post(payload.toString().toRequestBody("application/json; charset=utf-8".toMediaType()))
                .build()
            client.newCall(request).execute().use { response ->
                val body = response.body?.string().orEmpty()
                if (!response.isSuccessful || body.isBlank() || body.contains("<html", ignoreCase = true)) {
                    return@withContext Result.failure(Exception("Admin login service unavailable (HTTP ${response.code})."))
                }
                val json = JSONObject(body)
                if (json.optString("status") != "SUCCESS" || json.optString("sessionToken").isBlank()) {
                    return@withContext Result.failure(Exception(json.optString("message", "Admin login failed.")))
                }
                Result.success(json)
            }
        } catch (e: Exception) {
            Log.e(TAG, "Server-side admin authentication failed", e)
            Result.failure(e)
        }
    }

    suspend fun updateAdminCredentials(
        webAppUrl: String,
        sessionToken: String,
        username: String,
        password: String
    ): Result<String> = withContext(Dispatchers.IO) {
        if (sessionToken.isBlank()) return@withContext Result.failure(Exception("Admin session expired. Please sign in again."))
        if (username.trim().length < 3 || password.length < 10) {
            return@withContext Result.failure(Exception("Admin username must be 3+ characters and password must be 10+ characters."))
        }
        try {
            val payload = JSONObject().apply {
                put("action", "UPDATE_ADMIN_CREDENTIALS")
                put("sessionToken", sessionToken)
                put("username", username.trim())
                put("password", password)
            }
            val request = Request.Builder().url(webAppUrl.trim())
                .header("Accept", "application/json")
                .post(payload.toString().toRequestBody("application/json; charset=utf-8".toMediaType()))
                .build()
            client.newCall(request).execute().use { response ->
                val body = response.body?.string().orEmpty()
                if (!response.isSuccessful || body.isBlank()) return@withContext Result.failure(Exception("Could not update admin credentials."))
                val json = JSONObject(body)
                if (json.optString("status") != "SUCCESS") return@withContext Result.failure(Exception(json.optString("message", "Update failed.")))
                Result.success(json.optString("message", "Admin credentials updated."))
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun authenticateMember(webAppUrl: String, identifier: String, pin: String): Result<JSONObject> = withContext(Dispatchers.IO) {
        val urlValidation = validateWebAppUrl(webAppUrl)
        if (urlValidation != null) return@withContext Result.failure(Exception(urlValidation))
        if (identifier.isBlank() || pin.isBlank()) return@withContext Result.failure(Exception("Member ID and PIN are required."))

        try {
            val payload = JSONObject().apply {
                put("action", "AUTH_MEMBER")
                put("identifier", identifier.trim())
                put("pin", pin.trim())
            }
            val request = Request.Builder()
                .url(webAppUrl.trim())
                .header("Accept", "application/json")
                .post(payload.toString().toRequestBody("application/json; charset=utf-8".toMediaType()))
                .build()
            client.newCall(request).execute().use { response ->
                val body = response.body?.string().orEmpty()
                if (!response.isSuccessful || body.isBlank() || body.contains("<html", ignoreCase = true)) {
                    return@withContext Result.failure(Exception("Login service unavailable (HTTP ${response.code})."))
                }
                val json = JSONObject(body)
                if (json.optString("status") != "SUCCESS" || !json.optBoolean("authenticated", false)) {
                    return@withContext Result.failure(Exception(json.optString("message", "Login failed.")))
                }
                Result.success(json)
            }
        } catch (e: Exception) {
            Log.e(TAG, "Server-side member authentication failed", e)
            Result.failure(e)
        }
    }

    fun validateWebAppUrl(url: String): String? {
        val trimmed = url.trim()
        if (trimmed.isBlank()) {
            return "Google Apps Script URL is empty."
        }
        if (trimmed.contains("/macros/library/") || trimmed.contains("/home/projects/")) {
            return "⚠️ Invalid Web App URL! You pasted a Google Apps Script Library link.\n\nTo get the Web App Executable URL:\n1. Open Google Sheet -> Extensions -> Apps Script\n2. Click 'Deploy' (top right) -> 'New deployment'\n3. Select type 'Web app'\n4. Set 'Who has access' to 'Anyone'\n5. Click 'Deploy' and copy the URL ending in '/exec' (starts with 'https://script.google.com/macros/s/')."
        }
        if (trimmed.contains("docs.google.com/spreadsheets")) {
            return "⚠️ Invalid URL! You pasted a Google Sheet link instead of the Apps Script Web App URL.\n\nIn your Google Sheet, go to Extensions -> Apps Script -> Deploy -> New deployment -> Web app -> Access: Anyone, and use the Web App URL."
        }
        if (!trimmed.startsWith("http://") && !trimmed.startsWith("https://")) {
            return "⚠️ Invalid URL format. Must start with https://script.google.com/macros/s/..."
        }
        return null
    }

    suspend fun syncWithGoogleSheets(
        webAppUrl: String,
        members: List<MemberEntity>,
        plans: List<PlanEntity>,
        installments: List<InstallmentEntity>,
        winners: List<com.example.ui.viewmodel.WinnerModel> = emptyList(),
        announcements: List<com.example.ui.viewmodel.AnnouncementModel> = emptyList(),
        assets: List<com.example.data.db.AssetEntity> = emptyList(),
        sipTransactions: List<com.example.data.db.SipTransactionEntity> = emptyList(),
        adminSessionToken: String = ""
    ): SyncResult = withContext(Dispatchers.IO) {
        val urlValidation = validateWebAppUrl(webAppUrl)
        if (urlValidation != null) {
            Log.e(TAG, urlValidation)
            return@withContext SyncResult.Error(urlValidation)
        }

        try {
            val cleanUrl = webAppUrl.trim()
            Log.d(TAG, "Preparing sync payload with assets and sip transactions")

            // Implement unique identifier logic to verify no duplicates exist
            val uniqueMembers = members.associateBy { it.memberId }.values.toList()
            val uniquePlans = plans.associateBy { "${it.memberId}_${it.planNumber}" }.values.toList()
            // Using member ID and payment details as unique transaction identifier
            val uniquePayments = installments.associateBy { "${it.memberId}_${it.planId}_${it.monthNumber}" }.values.toList()

            val sheetMembers = uniqueMembers.map { it.toSheetModel() }
            val sheetPlans = uniquePlans.map { it.toSheetModel() }
            val sheetPayments = uniquePayments.map { it.toSheetModel() }

            val payload = JSONObject().apply {
                put("action", "SYNC_ALL")
                put("app", "Quantum Investment")
                put("sessionToken", adminSessionToken)
                
                val assetsArray = org.json.JSONArray()
                assets.forEach { a -> 
                    val obj = org.json.JSONObject()
                    obj.put("assetId", a.assetId)
                    obj.put("assetName", a.assetName)
                    obj.put("category", a.category)
                    obj.put("livePrice", a.livePrice)
                    obj.put("lastUpdated", a.lastUpdated)
                    obj.put("googleFinanceFormula", a.googleFinanceFormula)
                    obj.put("tickerSymbol", a.tickerSymbol)
                    assetsArray.put(obj)
                }
                put("assets", assetsArray)

                val sipArray = org.json.JSONArray()
                sipTransactions.forEach { t -> 
                    val obj = org.json.JSONObject()
                    obj.put("transactionId", t.transactionId)
                    obj.put("memberId", t.memberId)
                    obj.put("assetId", t.assetId)
                    obj.put("type", t.type)
                    obj.put("amount", t.amount)
                    obj.put("units", t.units)
                    obj.put("date", t.date)
                    obj.put("remarks", t.remarks ?: "")
                    sipArray.put(obj)
                }
                put("sip_transactions", sipArray)

                val membersArray = JSONArray()
                sheetMembers.forEach { m ->
                    membersArray.put(JSONObject().apply {
                        put("memberId", m.memberId)
                        put("name", m.name)
                        put("mobile", m.mobile)
                        put("sponsorId", m.sponsorId ?: "")
                        put("joiningDate", m.joiningDate)
                        put("passwordPin", m.passwordPin)
                        put("status", m.status)
                        put("photoUri", m.photoUri ?: "")
                    })
                }
                put("members", membersArray)

                val plansArray = JSONArray()
                sheetPlans.forEach { p ->
                    plansArray.put(JSONObject().apply {
                        put("planId", p.planId)
                        put("memberId", p.memberId)
                        put("planNumber", p.planNumber)
                        put("monthlyAmount", p.monthlyAmount)
                        put("durationMonths", p.durationMonths)
                        put("startDate", p.startDate)
                        put("expectedCompletionDate", p.expectedCompletionDate)
                        put("status", p.status)
                    })
                }
                put("plans", plansArray)

                val installmentsArray = JSONArray()
                sheetPayments.forEach { inst ->
                    installmentsArray.put(JSONObject().apply {
                        put("installmentId", inst.installmentId)
                        put("planId", inst.planId)
                        put("memberId", inst.memberId)
                        put("monthNumber", inst.monthNumber)
                        put("dueDate", inst.dueDate)
                        put("amount", inst.amount)
                        put("status", inst.status)
                        put("paymentDate", inst.paymentDate ?: "")
                        put("transactionNumber", inst.transactionNumber ?: "")
                        put("remarks", inst.remarks ?: "")
                    })
                }
                put("installments", installmentsArray)

                val winnersArray = JSONArray()
                winners.forEach { w ->
                    winnersArray.put(JSONObject().apply {
                        put("memberId", w.memberId)
                        put("name", w.name)
                        put("monthName", w.monthName)
                        put("prizeAmount", w.prizeAmount)
                        put("dateAnnounced", w.dateAnnounced)
                        put("remarks", w.remarks)
                    })
                }
                put("winners", winnersArray)

                val announcementsArray = JSONArray()
                announcements.forEach { a ->
                    announcementsArray.put(JSONObject().apply {
                        put("id", a.id)
                        put("title", a.title)
                        put("message", a.message)
                        put("datePosted", a.datePosted)
                        put("category", a.category)
                        put("isActive", a.isActive)
                        put("mustAcknowledgeOnLogin", a.mustAcknowledgeOnLogin)
                        put("author", a.author)
                    })
                }
                put("announcements", announcementsArray)
            }

            val payloadString = payload.toString()
            Log.d(TAG, "POSTing to WebApp URL: $cleanUrl")
            Log.d(TAG, "Payload byte size: ${payloadString.toByteArray().size}")

            val requestBody = payloadString.toRequestBody("text/plain; charset=utf-8".toMediaType())
            val request = Request.Builder()
                .url(cleanUrl)
                .post(requestBody)
                .build()

            var response = client.newCall(request).execute()
            var redirectCount = 0
            while (response.code in 300..399 && redirectCount < 5) {
                val redirectUrl = response.header("Location") ?: break
                response.close()
                Log.d(TAG, "Following redirect ($redirectCount) to: $redirectUrl")
                val redirectRequest = Request.Builder().url(redirectUrl).get().build()
                response = client.newCall(redirectRequest).execute()
                redirectCount++
            }
            Log.d(TAG, "Final HTTP Response Code: ${response.code}, Message: ${response.message}")

            val responseBody = response.body?.string() ?: ""
            Log.d(TAG, "Server Response Body: $responseBody")

            if (response.code == 401 || response.code == 403 || responseBody.contains("<html", ignoreCase = true) || responseBody.contains("<!DOCTYPE", ignoreCase = true)) {
                val cleanErr = "HTTP ${response.code} Unauthorized: Google Apps Script needs 'Who has access' set to 'Anyone'.\n\nFix Steps:\n1. Open Google Sheet -> Extensions -> Apps Script\n2. Click 'Deploy' -> 'New deployment'\n3. Type: 'Web app', Execute as: 'Me', Who has access: 'Anyone'\n4. Click 'Deploy' and copy the new Web App URL."
                Log.e(TAG, cleanErr)
                return@withContext SyncResult.Error(cleanErr)
            }

            if (response.isSuccessful || response.code == 200) {
                if (responseBody.isNotBlank()) {
                    try {
                        val jsonResp = JSONObject(responseBody)
                        val status = jsonResp.optString("status", "")
                        if (status.equals("ERROR", ignoreCase = true)) {
                            val msg = jsonResp.optString("message", "Apps Script returned error")
                            Log.e(TAG, "Google Apps Script Execution Error: $msg")
                            return@withContext SyncResult.Error("Google Apps Script Error: ${msg.take(120)}")
                        }
                    } catch (e: Exception) {
                        Log.w(TAG, "Response body was not JSON: $responseBody")
                        return@withContext SyncResult.Error("Sheet URL returned non-JSON response. Ensure Web App URL is deployed with Access: Anyone.")
                    }
                }

                val totalRecords = members.size + plans.size + installments.size + winners.size + announcements.size + assets.size + sipTransactions.size
                Log.d(TAG, "Sync successful! Total synced records: $totalRecords")
                SyncResult.Success("Successfully synced $totalRecords records (${members.size} Members, ${plans.size} Plans, ${installments.size} Payments, ${assets.size} Assets, ${sipTransactions.size} SIP Entries) with Google Sheets!", totalRecords)
            } else {
                val shortBody = if (responseBody.contains("<html", ignoreCase = true)) "HTML error page" else responseBody.take(100)
                val errorDetails = "Server HTTP ${response.code} ${response.message}: $shortBody"
                Log.e(TAG, errorDetails)
                SyncResult.Error(errorDetails)
            }
        } catch (e: Exception) {
            Log.e(TAG, "Exception during Google Sheets sync", e)
            val msg = e.localizedMessage ?: "Connection failed"
            val cleanMsg = if (msg.contains("<html", ignoreCase = true)) "HTML error response" else msg.take(120)
            SyncResult.Error("Network/Sync error: $cleanMsg")
        }
    }

    companion object {
        val SAMPLE_APPS_SCRIPT_CODE = """
            // ==========================================
            // QUANTUM INVESTMENT - MASTER GOOGLE APPS SCRIPT
            // ==========================================
            // Instructions:
            // 1. In Google Sheet, click 'Extensions' -> 'Apps Script'.
            // 2. Select and DELETE all existing code, then PASTE this complete script.
            // 3. Click 'Save' (Ctrl+S).
            // 4. Click 'Deploy' -> 'New deployment'.
            // 5. Select type: 'Web app'.
            // 6. Set Description: 'Quantum Investment Sync v2'.
            // 7. Set 'Execute as': 'Me' (your email).
            // 8. Set 'Who has access': 'Anyone'. (CRITICAL!)
            // 9. Click 'Deploy', authorize if asked, and copy the Web App URL (ending in /exec).
            // 10. Paste the URL in your Quantum Investment Android App -> Google Sheets Sync.
            // ==========================================

            function onOpen() {
              SpreadsheetApp.getUi().createMenu("Quantum Investment")
                .addItem("Set / Change Admin Login", "setQuantumAdminCredentials")
                .addItem("Create / Verify All 7 Tabs", "menuInitSheets")
                .addToUi();
            }

            function menuInitSheets() {
              var ss = SpreadsheetApp.getActiveSpreadsheet();
              ensureAll7SheetsExist(ss);
              SpreadsheetApp.getActiveSpreadsheet().toast("सभी 7 शीट्स (Members, Plans, Payments, Winners, Announcements, Assets, SIP_Transactions) तैयार हैं!", "Quantum Success", 5);
            }

            function menuRefreshFormulas() {
              SpreadsheetApp.getActiveSpreadsheet().toast("एसेट्स के गूगल फाइनेंस फॉर्मूला अपडेट हो रहे हैं...", "Quantum Status", 3);
            }

            function menuInitSheets() {
              var ss = SpreadsheetApp.getActiveSpreadsheet();
              ensureAll7SheetsExist(ss);
              ss.toast("All Quantum Investment sheets are ready.", "Quantum Investment", 5);
            }
            
            function onOpen() {
              SpreadsheetApp.getUi().createMenu("Quantum Investment")
                .addItem("Set / Change Admin Login", "setQuantumAdminCredentials")
                .addItem("Create / Verify All 7 Tabs", "menuInitSheets")
                .addToUi();
            }
            
            function menuInitSheets() {
              var ss = SpreadsheetApp.getActiveSpreadsheet();
              ensureAll7SheetsExist(ss);
              ss.toast("All Quantum Investment sheets are ready.", "Quantum Investment", 5);
            }
            
            function onOpen() {
              SpreadsheetApp.getUi().createMenu("Quantum Investment")
                .addItem("Set / Change Admin Login", "setQuantumAdminCredentials")
                .addItem("Create / Verify All 7 Tabs", "menuInitSheets")
                .addToUi();
            }
            
            function menuInitSheets() {
              var ss = SpreadsheetApp.getActiveSpreadsheet();
              ensureAll7SheetsExist(ss);
              ss.toast("All Quantum Investment sheets are ready.", "Quantum Investment", 5);
            }
            
            function onOpen() {
              SpreadsheetApp.getUi().createMenu("Quantum Investment")
                .addItem("Set / Change Admin Login", "setQuantumAdminCredentials")
                .addItem("Create / Verify All 7 Tabs", "menuInitSheets")
                .addToUi();
            }
            
            function doGet(e) {
              try {
                var ss = SpreadsheetApp.getActiveSpreadsheet();
                ensureAll7SheetsExist(ss);
            
                if (e && e.parameter && e.parameter.data) {
                  var writePayload = JSON.parse(e.parameter.data);
                  if (!isValidAdminSession(writePayload.sessionToken)) {
                    return jsonResponse({status:"ERROR", code:"AUTH_REQUIRED", message:"Authenticated administrator session required."});
                  }
                  delete writePayload.sessionToken;
                  return processSyncData(ss, JSON.stringify(writePayload));
                }
            
                var action = e && e.parameter ? e.parameter.action : "";
            
                if (action === "initAllSheets") {
                  ensureAll7SheetsExist(ss);
                  return ContentService.createTextOutput(JSON.stringify({
                    status: "SUCCESS",
                    message: "All 7 sheets created and verified successfully in Google Spreadsheet!"
                  })).setMimeType(ContentService.MimeType.JSON);
                }
            
                if (action === "getAllData" || action === "getPayments" || action === "getData") {
                  var token = e && e.parameter ? String(e.parameter.token || "") : "";
                  if (!isValidAdminSession(token)) {
                    return jsonResponse({status:"ERROR", code:"AUTH_REQUIRED", message:"Administrator sign-in required."});
                  }
                  return getAllDataForAdmin(ss);
                }
            
                return ContentService.createTextOutput(JSON.stringify({
                  status: "SUCCESS",
                  message: "Google Apps Script Backend Active and Ready!"
                })).setMimeType(ContentService.MimeType.JSON);
            
              } catch (err) {
                return ContentService.createTextOutput(JSON.stringify({
                  status: "ERROR",
                  message: err.toString()
                })).setMimeType(ContentService.MimeType.JSON);
              }
            }
            
            function doPost(e) {
              try {
                var rawData = e && e.postData && e.postData.contents ? e.postData.contents : "";
                if (!rawData && e && e.parameter && e.parameter.data) rawData = e.parameter.data;
                if (!rawData) return jsonResponse({status:"ERROR", message:"No request payload provided."});
            
                var request = JSON.parse(rawData);
                if (request.action === "AUTH_MEMBER") return authenticateMember(request);
                if (request.action === "CHANGE_MEMBER_PIN") return changeMemberPin(request);
                if (request.action === "AUTH_ADMIN") return authenticateAdmin(request);
                if (!isValidAdminSession(request.sessionToken)) {
                  return jsonResponse({status:"ERROR", code:"AUTH_REQUIRED", message:"Administrator sign-in required."});
                }
                if (request.action === "UPDATE_ADMIN_CREDENTIALS") return updateAdminCredentials(request);
                if (request.action === "DELETE_MEMBER") return deleteMemberFromSheets(request);
                if (request.action === "DELETE_RECORD") return deleteSheetRecord(request);
                delete request.sessionToken;
                return processSyncData(SpreadsheetApp.getActiveSpreadsheet(), JSON.stringify(request));
              } catch (err) {
                return jsonResponse({status:"ERROR", message:String(err)});
              }
            }
            
            function jsonResponse(value) {
              return ContentService.createTextOutput(JSON.stringify(value))
                .setMimeType(ContentService.MimeType.JSON);
            }
            
            function setQuantumAdminCredentials() {
              var ui = SpreadsheetApp.getUi();
              var userPrompt = ui.prompt("Quantum Investment Admin", "Enter a new admin username:", ui.ButtonSet.OK_CANCEL);
              if (userPrompt.getSelectedButton() !== ui.Button.OK) return;
              var username = String(userPrompt.getResponseText() || "").trim();
              if (username.length < 3) {
                ui.alert("Username must contain at least 3 characters.");
                return;
              }
              var passPrompt = ui.prompt("Quantum Investment Admin", "Enter a strong admin password (at least 10 characters):", ui.ButtonSet.OK_CANCEL);
              if (passPrompt.getSelectedButton() !== ui.Button.OK) return;
              var password = String(passPrompt.getResponseText() || "");
              if (password.length < 10) {
                ui.alert("Password must contain at least 10 characters.");
                return;
              }
              var salt = Utilities.getUuid();
              var digest = Utilities.computeDigest(Utilities.DigestAlgorithm.SHA_256, salt + ":" + password, Utilities.Charset.UTF_8);
              PropertiesService.getScriptProperties().setProperties({
                QI_ADMIN_USERNAME: username,
                QI_ADMIN_SALT: salt,
                QI_ADMIN_HASH: Utilities.base64Encode(digest)
              }, true);
              ui.alert("Admin login saved securely in Apps Script properties. The password is not stored in plain text.");
            }
            
            function authenticateAdmin(request) {
              var username = String(request.username || "").trim();
              var password = String(request.password || "");
              var props = PropertiesService.getScriptProperties();
              var savedUser = props.getProperty("QI_ADMIN_USERNAME") || "";
              var salt = props.getProperty("QI_ADMIN_SALT") || "";
              var savedHash = props.getProperty("QI_ADMIN_HASH") || "";
              if (!savedUser || !salt || !savedHash) {
                return jsonResponse({status:"ERROR", message:"Admin login is not configured. Run 'Set Admin Login' from the Quantum Investment menu in Apps Script."});
              }
              var cache = CacheService.getScriptCache();
              var key = "admin_login_" + Utilities.base64EncodeWebSafe(Utilities.computeDigest(Utilities.DigestAlgorithm.SHA_256, username.toLowerCase())).substring(0, 40);
              var attempts = Number(cache.get(key) || "0");
              if (attempts >= 5) return jsonResponse({status:"ERROR", message:"Too many admin login attempts. Try again in 15 minutes."});
              var digest = Utilities.computeDigest(Utilities.DigestAlgorithm.SHA_256, salt + ":" + password, Utilities.Charset.UTF_8);
              var suppliedHash = Utilities.base64Encode(digest);
              if (username.toLowerCase() !== savedUser.toLowerCase() || suppliedHash !== savedHash) {
                cache.put(key, String(attempts + 1), 900);
                return jsonResponse({status:"ERROR", message:"Invalid administrator username or password."});
              }
              cache.remove(key);
              var token = Utilities.getUuid() + Utilities.getUuid();
              cache.put("qi_admin_session_" + token, "ADMIN", 21600);
              return jsonResponse({status:"SUCCESS", authenticated:true, sessionToken:token, username:savedUser});
            }
            
            function isValidAdminSession(token) {
              if (!token || String(token).length < 32) return false;
              return CacheService.getScriptCache().get("qi_admin_session_" + String(token)) === "ADMIN";
            }
            
            function deleteSheetRecord(request) {
              var type = String(request.recordType || "").trim().toUpperCase();
              var recordId = String(request.recordId || "").trim();
              if (!type || !recordId) return jsonResponse({status:"ERROR", message:"Record type and ID are required."});
              var ss = SpreadsheetApp.getActiveSpreadsheet();
              ensureAll7SheetsExist(ss);
              var sheetName = "";
              var column = 1;
              if (type === "PLAN") {
                deleteRowsMatchingValue(ss.getSheetByName("Payments"), 2, recordId);
                sheetName = "Plans";
              } else if (type === "PAYMENT") {
                sheetName = "Payments";
              } else if (type === "ASSET") {
                sheetName = "Assets";
              } else if (type === "SIP") {
                sheetName = "SIP_Transactions";
              } else if (type === "WINNER") {
                sheetName = "Winners";
                column = 3;
              } else if (type === "ANNOUNCEMENT") {
                sheetName = "Announcements";
              } else {
                return jsonResponse({status:"ERROR", message:"Unsupported record type."});
              }
              var sheet = ss.getSheetByName(sheetName);
              if (!sheet || sheet.getLastRow() < 2) return jsonResponse({status:"ERROR", message:"Record was not found."});
              var values = sheet.getRange(2, column, sheet.getLastRow() - 1, 1).getValues();
              var deleted = 0;
              for (var i = values.length - 1; i >= 0; i--) {
                if (String(values[i][0] || "").trim().toLowerCase() === recordId.toLowerCase()) {
                  sheet.deleteRow(i + 2);
                  deleted++;
                }
              }
              if (deleted === 0) return jsonResponse({status:"ERROR", message:"Record was not found."});
              return jsonResponse({status:"SUCCESS", message:type + " record deleted from Google Sheet."});
            }
            
            function deleteMemberFromSheets(request) {
              var memberId = String(request.memberId || "").trim();
              if (!memberId || memberId.toUpperCase() === "ADMIN001") {
                return jsonResponse({status:"ERROR", message:"A valid member ID is required."});
              }
              var ss = SpreadsheetApp.getActiveSpreadsheet();
              ensureAll7SheetsExist(ss);
              var memberSheet = ss.getSheetByName("Members");
              var memberValues = memberSheet.getDataRange().getValues();
              var idCol = findHeaderIndex(memberValues[0], ["memberid", "id", "memberno", "sno", "serial"], 0) + 1;
              var memberRow = -1;
              for (var i = 1; i < memberValues.length; i++) {
                if (String(memberValues[i][idCol - 1] || "").trim().toLowerCase() === memberId.toLowerCase()) {
                  memberRow = i + 1;
                  break;
                }
              }
              if (memberRow < 0) return jsonResponse({status:"ERROR", message:"Member was not found in Google Sheet."});
            
              deleteRowsMatchingValue(ss.getSheetByName("Payments"), 3, memberId);
              deleteRowsMatchingValue(ss.getSheetByName("Plans"), 2, memberId);
              deleteRowsMatchingValue(ss.getSheetByName("SIP_Transactions"), 2, memberId);
              memberSheet.deleteRow(memberRow);
              return jsonResponse({status:"SUCCESS", message:"Member and associated sheet records deleted."});
            }
            
            function deleteRowsMatchingValue(sheet, columnNumber, targetValue) {
              if (!sheet || sheet.getLastRow() < 2) return;
              var values = sheet.getRange(2, columnNumber, sheet.getLastRow() - 1, 1).getValues();
              for (var i = values.length - 1; i >= 0; i--) {
                if (String(values[i][0] || "").trim().toLowerCase() === String(targetValue).trim().toLowerCase()) {
                  sheet.deleteRow(i + 2);
                }
              }
            }
            
            function updateAdminCredentials(request) {
              var username = String(request.username || "").trim();
              var password = String(request.password || "");
              if (username.length < 3 || password.length < 10) {
                return jsonResponse({status:"ERROR", message:"Admin username must be 3+ characters and password must be 10+ characters."});
              }
              var salt = Utilities.getUuid();
              var digest = Utilities.computeDigest(Utilities.DigestAlgorithm.SHA_256, salt + ":" + password, Utilities.Charset.UTF_8);
              PropertiesService.getScriptProperties().setProperties({
                QI_ADMIN_USERNAME: username,
                QI_ADMIN_SALT: salt,
                QI_ADMIN_HASH: Utilities.base64Encode(digest)
              }, true);
              CacheService.getScriptCache().remove("qi_admin_session_" + String(request.sessionToken || ""));
              return jsonResponse({status:"SUCCESS", message:"Admin credentials updated."});
            }
            
            function getAllDataForAdmin(ss) {
              ensureAll7SheetsExist(ss);
            
                  var mSheet = ss.getSheetByName("Members");
                  var mData = mSheet ? mSheet.getDataRange().getValues() : [];
                  var mList = [];
                  if (mData.length > 1) {
                    var mHeaders = mData[0];
                    var idIdx = findHeaderIndex(mHeaders, ["memberid", "id", "memberno", "sno", "serial", "सदस्यid", "सदस्यकोड", "क्र"], 0);
                    var nameIdx = findHeaderIndex(mHeaders, ["name", "membername", "customername", "नाम", "सदस्यनाम"], 1);
                    var mobIdx = findHeaderIndex(mHeaders, ["mobile", "phone", "contact", "mobileno", "फोन", "मोबाइल"], 2);
                    var spIdx = findHeaderIndex(mHeaders, ["sponsorid", "referralid", "sponsor", "referral", "refral", "स्पॉन्सर", "रेफरल"], 3);
                    var dateIdx = findHeaderIndex(mHeaders, ["joiningdate", "date", "दिनांक", "तारीख"], 4);
                    var pinIdx = findHeaderIndex(mHeaders, ["passwordpin", "password", "pin", "पासवर्ड", "पिन"], 5);
                    var statIdx = findHeaderIndex(mHeaders, ["status", "स्थिति"], 6);
                    var photoIdx = findHeaderIndex(mHeaders, ["photo", "photouri", "profilepic", "image", "avatar", "फोटो", "पिक"], 7);
            
                    for (var i = 1; i < mData.length; i++) {
                      var row = mData[i];
                      var mId = String(row[idIdx] !== undefined ? row[idIdx] : "").trim();
                      if (mId) {
                        mList.push({
                          memberId: mId,
                          name: String(row[nameIdx] !== undefined ? row[nameIdx] : "").trim(),
                          mobile: String(row[mobIdx] !== undefined ? row[mobIdx] : "").trim(),
                          sponsorId: String(row[spIdx] !== undefined ? row[spIdx] : "").trim(),
                          joiningDate: String(row[dateIdx] !== undefined ? row[dateIdx] : "").trim(),
                          status: String(row[statIdx] !== undefined ? row[statIdx] : "Active").trim(),
                          photoUri: String(row[photoIdx] !== undefined ? row[photoIdx] : "").trim()
                        });
                      }
                    }
                  }
            
                  var pSheet = ss.getSheetByName("Plans");
                  var pData = pSheet ? pSheet.getDataRange().getValues() : [];
                  var pList = [];
                  if (pData.length > 1) {
                    for (var j = 1; j < pData.length; j++) {
                      if (pData[j][0] || pData[j][1]) {
                        pList.push({
                          planId: pData[j][0] || ("PLAN_" + j),
                          memberId: pData[j][1] || "",
                          planNumber: pData[j][2] || 1,
                          monthlyAmount: pData[j][3] || 500,
                          durationMonths: pData[j][4] || 24,
                          startDate: pData[j][5] || "",
                          expectedCompletionDate: pData[j][6] || "",
                          status: pData[j][7] || "Active"
                        });
                      }
                    }
                  }
            
                  var paySheet = ss.getSheetByName("Payments");
                  var payData = paySheet ? paySheet.getDataRange().getValues() : [];
                  var payList = [];
                  if (payData.length > 1) {
                    for (var k = 1; k < payData.length; k++) {
                      if (payData[k][0] || payData[k][2]) {
                        payList.push({
                          installmentId: payData[k][0] || ("INST_" + k),
                          planId: payData[k][1] || "",
                          memberId: payData[k][2] || "",
                          monthNumber: payData[k][3] || 1,
                          dueDate: payData[k][4] || "",
                          amount: payData[k][5] || 500,
                          status: payData[k][6] || "Pending",
                          paymentDate: payData[k][7] || "",
                          transactionNumber: payData[k][8] || "",
                          remarks: payData[k][9] || ""
                        });
                      }
                    }
                  }
            
                  var wSheet = ss.getSheetByName("Winners");
                  var wData = wSheet ? wSheet.getDataRange().getValues() : [];
                  var wList = [];
                  if (wData.length > 1) {
                    for (var l = 1; l < wData.length; l++) {
                      if (wData[l][0] || wData[l][1]) {
                        wList.push({
                          memberId: wData[l][0] || "",
                          name: wData[l][1] || "",
                          monthName: wData[l][2] || "",
                          prizeAmount: wData[l][3] || "₹12,000",
                          dateAnnounced: wData[l][4] || "",
                          remarks: wData[l][5] || "",
                          isActive: String(wData[l][6]).toLowerCase() === "true"
                        });
                      }
                    }
                  }
            
                  var aSheet = ss.getSheetByName("Announcements");
                  var aData = aSheet ? aSheet.getDataRange().getValues() : [];
                  var aList = [];
                  if (aData.length > 1) {
                    for (var m = 1; m < aData.length; m++) {
                      if (aData[m][0] || aData[m][1]) {
                        aList.push({
                          id: aData[m][0] || ("ANN_" + m),
                          title: aData[m][1] || "",
                          message: aData[m][2] || "",
                          datePosted: aData[m][3] || "",
                          category: aData[m][4] || "Notice",
                          isActive: String(aData[m][5]).toLowerCase() !== "false",
                          mustAcknowledgeOnLogin: String(aData[m][6]).toLowerCase() === "true",
                          author: aData[m][7] || "Admin"
                        });
                      }
                    }
                  }
            
                  var astSheet = ss.getSheetByName("Assets");
                  var astData = astSheet ? astSheet.getDataRange().getValues() : [];
                  var astList = [];
                  if (astData.length > 1) {
                    for (var n = 1; n < astData.length; n++) {
                      if (astData[n][0] || astData[n][1]) {
                        astList.push({
                          assetId: astData[n][0] || "",
                          assetName: astData[n][1] || "",
                          category: astData[n][2] || "",
                          livePrice: astData[n][3] || 0.0,
                          googleFinanceFormula: astData[n][4] || "",
                          tickerSymbol: astData[n][5] || "",
                          lastUpdated: astData[n][6] || ""
                        });
                      }
                    }
                  }
            
                  var sipSheet = ss.getSheetByName("SIP_Transactions");
                  var sipData = sipSheet ? sipSheet.getDataRange().getValues() : [];
                  var sipList = [];
                  if (sipData.length > 1) {
                    for (var s = 1; s < sipData.length; s++) {
                      if (sipData[s][0] || sipData[s][1]) {
                        sipList.push({
                          transactionId: sipData[s][0] || ("SIP_" + s),
                          memberId: sipData[s][1] || "",
                          assetId: sipData[s][2] || "",
                          type: sipData[s][3] || "BUY",
                          amount: sipData[s][4] || 0.0,
                          units: sipData[s][5] || 0.0,
                          date: sipData[s][6] || "",
                          remarks: sipData[s][7] || ""
                        });
                      }
                    }
                  }
                  return {
                    status: "SUCCESS",
                    members: mList,
                    plans: pList,
                    payments: payList,
                    installments: payList,
                    winners: wList,
                    announcements: aList,
                    assets: astList,
                    sip_transactions: sipList
                  };
            }
            
            function changeMemberPin(request) {
              var memberId = String(request.memberId || "").trim();
              var currentPin = String(request.currentPin || "").trim();
              var newPin = String(request.newPin || "").trim();
              if (!memberId || !currentPin || newPin.length < 4) {
                return jsonResponse({status:"ERROR", message:"Member ID, current PIN and a new PIN of at least 4 characters are required."});
              }
              var cache = CacheService.getScriptCache();
              var key = "member_pin_change_" + Utilities.base64EncodeWebSafe(
                Utilities.computeDigest(Utilities.DigestAlgorithm.SHA_256, memberId.toLowerCase())
              ).substring(0, 40);
              var attempts = Number(cache.get(key) || "0");
              if (attempts >= 5) return jsonResponse({status:"ERROR", message:"Too many PIN change attempts. Try again in 15 minutes."});
            
              var sheet = SpreadsheetApp.getActiveSpreadsheet().getSheetByName("Members");
              var values = sheet.getDataRange().getValues();
              if (values.length < 2) return jsonResponse({status:"ERROR", message:"Member account not found."});
              var headers = values[0];
              var idIdx = findHeaderIndex(headers, ["memberid", "id", "memberno", "sno", "serial"], 0);
              var pinIdx = findHeaderIndex(headers, ["passwordpin", "password", "pin"], 5);
              for (var i = 1; i < values.length; i++) {
                if (String(values[i][idIdx] || "").trim().toLowerCase() === memberId.toLowerCase()) {
                  if (String(values[i][pinIdx] || "").trim() !== currentPin) {
                    cache.put(key, String(attempts + 1), 900);
                    return jsonResponse({status:"ERROR", message:"Current PIN is incorrect."});
                  }
                  sheet.getRange(i + 1, pinIdx + 1).setValue(newPin);
                  cache.remove(key);
                  return jsonResponse({status:"SUCCESS", message:"Member PIN updated successfully."});
                }
              }
              cache.put(key, String(attempts + 1), 900);
              return jsonResponse({status:"ERROR", message:"Member account not found or current PIN is incorrect."});
            }
            
            function authenticateMember(request) {
              var identifier = String(request.identifier || "").trim().toLowerCase();
              var pin = String(request.pin || "").trim();
              if (!identifier || !pin) {
                return jsonResponse({status:"ERROR", message:"Member ID and PIN are required."});
              }
            
              var cache = CacheService.getScriptCache();
              var throttleKey = "member_login_" + Utilities.base64EncodeWebSafe(
                Utilities.computeDigest(Utilities.DigestAlgorithm.SHA_256, identifier)
              ).substring(0, 40);
              var attempts = Number(cache.get(throttleKey) || "0");
              if (attempts >= 5) {
                return jsonResponse({status:"ERROR", message:"Too many attempts. Please try again after 15 minutes."});
              }
            
              var ss = SpreadsheetApp.getActiveSpreadsheet();
              ensureAll7SheetsExist(ss);
              var sheet = ss.getSheetByName("Members");
              var values = sheet.getDataRange().getValues();
              if (values.length < 2) {
                cache.put(throttleKey, String(attempts + 1), 900);
                return jsonResponse({status:"ERROR", message:"Account not found or PIN incorrect."});
              }
            
              var headers = values[0];
              var idIdx = findHeaderIndex(headers, ["memberid", "id", "memberno", "sno", "serial", "सदस्यid", "सदस्यकोड", "क्र"], 0);
              var nameIdx = findHeaderIndex(headers, ["name", "membername", "customername", "नाम", "सदस्यनाम"], 1);
              var mobIdx = findHeaderIndex(headers, ["mobile", "phone", "contact", "mobileno", "फोन", "मोबाइल"], 2);
              var pinIdx = findHeaderIndex(headers, ["passwordpin", "password", "pin", "पासवर्ड", "पिन"], 5);
              var statusIdx = findHeaderIndex(headers, ["status", "स्थिति"], 6);
              var photoIdx = findHeaderIndex(headers, ["photo", "photouri", "profilepic", "image", "avatar", "फोटो", "पिक"], 7);
              var matched = null;
            
              for (var i = 1; i < values.length; i++) {
                var row = values[i];
                var memberId = String(row[idIdx] || "").trim();
                var name = String(row[nameIdx] || "").trim();
                var mobile = String(row[mobIdx] || "").replace(/\\s/g, "");
                var status = String(row[statusIdx] || "Active").trim().toLowerCase();
                var idMatch = identifier === memberId.toLowerCase();
                var mobileMatch = identifier.replace(/\\s/g, "") === mobile;
                var nameMatch = identifier === name.toLowerCase();
                if ((idMatch || mobileMatch || nameMatch) &&
                    String(row[pinIdx] || "").trim() === pin &&
                    status !== "inactive" && status !== "blocked") {
                  matched = {
                    memberId: memberId,
                    name: name,
                    mobile: String(row[mobIdx] || "").trim(),
                    sponsorId: String(row[findHeaderIndex(headers, ["sponsorid", "referralid", "sponsor", "referral", "refral", "स्पॉन्सर", "रेफरल"], 3)] || "").trim(),
                    joiningDate: String(row[findHeaderIndex(headers, ["joiningdate", "date", "दिनांक", "तारीख"], 4)] || "").trim(),
                    status: String(row[statusIdx] || "Active").trim(),
                    photoUri: String(row[photoIdx] || "").trim()
                  };
                  break;
                }
              }
            
              if (!matched) {
                cache.put(throttleKey, String(attempts + 1), 900);
                return jsonResponse({status:"ERROR", message:"Account not found or PIN incorrect."});
              }
              cache.remove(throttleKey);
            
              // Return only the authenticated member's records. Never return the PIN.
              var plans = [];
              var planSheet = ss.getSheetByName("Plans");
              var planRows = planSheet.getDataRange().getValues();
              for (var p = 1; p < planRows.length; p++) {
                if (String(planRows[p][1] || "").trim() === matched.memberId) {
                  plans.push({
                    planId: planRows[p][0], memberId: planRows[p][1], planNumber: planRows[p][2],
                    monthlyAmount: planRows[p][3], durationMonths: planRows[p][4],
                    startDate: planRows[p][5], expectedCompletionDate: planRows[p][6], status: planRows[p][7]
                  });
                }
              }
            
              var planIds = {};
              plans.forEach(function(plan) { planIds[String(plan.planId)] = true; });
              var payments = [];
              var paymentSheet = ss.getSheetByName("Payments");
              var paymentRows = paymentSheet.getDataRange().getValues();
              for (var q = 1; q < paymentRows.length; q++) {
                var paymentMember = String(paymentRows[q][2] || "").trim();
                var paymentPlan = String(paymentRows[q][1] || "").trim();
                if (paymentMember === matched.memberId && planIds[paymentPlan]) {
                  payments.push({
                    installmentId: paymentRows[q][0], planId: paymentRows[q][1], memberId: paymentRows[q][2],
                    monthNumber: paymentRows[q][3], dueDate: paymentRows[q][4], amount: paymentRows[q][5],
                    status: paymentRows[q][6], paymentDate: paymentRows[q][7],
                    transactionNumber: paymentRows[q][8], remarks: paymentRows[q][9]
                  });
                }
              }
            
              return jsonResponse({
                status:"SUCCESS",
                authenticated:true,
                members:[matched],
                plans:plans,
                payments:payments,
                installments:payments,
                winners:[],
                announcements:[],
                assets:[],
                sip_transactions:[]
              });
            }

            function processSyncData(ss, rawContent) {
              ensureAll7SheetsExist(ss);
              var json = JSON.parse(rawContent);

              // 1. Members Sheet
              var memberSheet = ss.getSheetByName("Members");
              if (json.members && json.members.length > 0) {
                var mData = memberSheet.getDataRange().getValues();
                var existingMIds = {};
                for (var i = 1; i < mData.length; i++) {
                  var rowMId = String(mData[i][0] || "").trim().toLowerCase();
                  var rowName = String(mData[i][1] || "").trim().toLowerCase();
                  var rowMobile = String(mData[i][2] || "").trim();
                  if (rowMId) existingMIds[rowMId] = i + 1;
                  if (rowMobile) existingMIds["mob_" + rowMobile] = i + 1;
                  if (rowName) existingMIds["name_" + rowName] = i + 1;
                }
                json.members.forEach(function(m) {
                  var mId = String(m.memberId || "").trim();
                  if (!mId) return;
                  var mIdKey = mId.toLowerCase();
                  var mobKey = "mob_" + String(m.mobile || "").trim();
                  var nameKey = "name_" + String(m.name || "").trim().toLowerCase();
                  var targetRow = existingMIds[mIdKey] || (m.mobile ? existingMIds[mobKey] : null) || (m.name ? existingMIds[nameKey] : null);

                  var rowValues = [
                    mId,
                    m.name || "",
                    m.mobile || "",
                    m.sponsorId || "",
                    m.joiningDate || "",
                    m.passwordPin || "12345",
                    m.status || "Active",
                    m.photoUri || ""
                  ];
                  if (targetRow) {
                    memberSheet.getRange(targetRow, 1, 1, rowValues.length).setValues([rowValues]);
                  } else {
                    memberSheet.appendRow(rowValues);
                    var newRow = memberSheet.getLastRow();
                    existingMIds[mIdKey] = newRow;
                    if (m.mobile) existingMIds[mobKey] = newRow;
                    if (m.name) existingMIds[nameKey] = newRow;
                  }
                });
              }

              // 2. Plans Sheet
              var planSheet = ss.getSheetByName("Plans");
              if (json.plans && json.plans.length > 0) {
                var pData = planSheet.getDataRange().getValues();
                var existingPIds = {};
                for (var j = 1; j < pData.length; j++) {
                  if (pData[j][1] && pData[j][2]) {
                    var pKey = String(pData[j][1]).trim() + "_" + String(pData[j][2]).trim();
                    existingPIds[pKey] = j + 1;
                  }
                  if (pData[j][0]) {
                    existingPIds[String(pData[j][0]).trim()] = j + 1;
                  }
                }
                json.plans.forEach(function(p) {
                  var pId = String(p.planId || "").trim();
                  var mId = String(p.memberId || "").trim();
                  var pNum = String(p.planNumber || "").trim();
                  var pKey = mId + "_" + pNum;
                  var rowValues = [
                    pId,
                    p.memberId || "",
                    p.planNumber || 1,
                    p.monthlyAmount || 500,
                    p.durationMonths || 24,
                    p.startDate || "",
                    p.expectedCompletionDate || "",
                    p.status || "Active"
                  ];
                  var targetRow = existingPIds[pKey] || existingPIds[pId];
                  if (targetRow) {
                    planSheet.getRange(targetRow, 1, 1, rowValues.length).setValues([rowValues]);
                  } else {
                    planSheet.appendRow(rowValues);
                    existingPIds[pKey] = planSheet.getLastRow();
                    existingPIds[pId] = planSheet.getLastRow();
                  }
                });
              }

              // 3. Payments Sheet
              var paySheet = ss.getSheetByName("Payments");
              if (json.installments && json.installments.length > 0) {
                var payData = paySheet.getDataRange().getValues();
                var existingInstIds = {};
                for (var k = 1; k < payData.length; k++) {
                  if (payData[k][1] && payData[k][2] && payData[k][3]) {
                    var instKey = String(payData[k][2]).trim() + "_" + String(payData[k][1]).trim() + "_" + String(payData[k][3]).trim();
                    existingInstIds[instKey] = k + 1;
                  }
                  if (payData[k][0]) {
                    existingInstIds[String(payData[k][0]).trim()] = k + 1;
                  }
                }
                json.installments.forEach(function(inst) {
                  var instId = String(inst.installmentId || "").trim();
                  var mId = String(inst.memberId || "").trim();
                  var pId = String(inst.planId || "").trim();
                  var mNum = String(inst.monthNumber || "").trim();
                  var instKey = mId + "_" + pId + "_" + mNum;
                  var rowValues = [
                    instId,
                    inst.planId || "",
                    inst.memberId || "",
                    inst.monthNumber || 1,
                    inst.dueDate || "",
                    inst.amount || 500,
                    inst.status || "Pending",
                    inst.paymentDate || "",
                    inst.transactionNumber || "",
                    inst.remarks || ""
                  ];
                  var targetRow = existingInstIds[instKey] || existingInstIds[instId];
                  if (targetRow) {
                    paySheet.getRange(targetRow, 1, 1, rowValues.length).setValues([rowValues]);
                  } else {
                    paySheet.appendRow(rowValues);
                    existingInstIds[instKey] = paySheet.getLastRow();
                    existingInstIds[instId] = paySheet.getLastRow();
                  }
                });
              }

              // 4. Winners Sheet
              var winnerSheet = ss.getSheetByName("Winners");
              if (json.winners && json.winners.length > 0) {
                var wData = winnerSheet.getDataRange().getValues();
                var existingWIdxs = {};
                for (var wi = 1; wi < wData.length; wi++) {
                  var monthKey = String(wData[wi][2] || "").trim().toLowerCase();
                  if (monthKey) existingWIdxs[monthKey] = wi + 1;
                }
                json.winners.forEach(function(w, idx) {
                  var mKey = String(w.monthName || "").trim().toLowerCase();
                  var targetRow = existingWIdxs[mKey];
                  var rowValues = [
                    w.memberId || "",
                    w.name || "",
                    w.monthName || "",
                    w.prizeAmount || "₹12,000",
                    w.dateAnnounced || "",
                    w.remarks || "Committee Lucky Draw Winner",
                    idx === 0 ? "TRUE" : "FALSE"
                  ];
                  if (targetRow) {
                    winnerSheet.getRange(targetRow, 1, 1, rowValues.length).setValues([rowValues]);
                  } else {
                    winnerSheet.appendRow(rowValues);
                    existingWIdxs[mKey] = winnerSheet.getLastRow();
                  }
                });
              }

              // 5. Announcements Sheet
              var annSheet = ss.getSheetByName("Announcements");
              if (json.announcements && json.announcements.length > 0) {
                var aData = annSheet.getDataRange().getValues();
                var existingAIdxs = {};
                for (var ai = 1; ai < aData.length; ai++) {
                  var aIdKey = String(aData[ai][0] || "").trim().toLowerCase();
                  var aTitleKey = String(aData[ai][1] || "").trim().toLowerCase();
                  if (aIdKey) existingAIdxs[aIdKey] = ai + 1;
                  if (aTitleKey) existingAIdxs[aTitleKey] = ai + 1;
                }
                json.announcements.forEach(function(ann) {
                  var idKey = String(ann.id || "").trim().toLowerCase();
                  var titleKey = String(ann.title || "").trim().toLowerCase();
                  var targetRow = existingAIdxs[idKey] || (titleKey ? existingAIdxs[titleKey] : null);
                  var rowValues = [
                    ann.id || "ANN_" + Date.now(),
                    ann.title || "",
                    ann.message || "",
                    ann.datePosted || "",
                    ann.category || "Notice",
                    ann.isActive === false ? "FALSE" : "TRUE",
                    ann.mustAcknowledgeOnLogin === false ? "FALSE" : "TRUE",
                    ann.author || "Qurratulain Committee"
                  ];
                  if (targetRow) {
                    annSheet.getRange(targetRow, 1, 1, rowValues.length).setValues([rowValues]);
                  } else {
                    annSheet.appendRow(rowValues);
                    var newLast = annSheet.getLastRow();
                    if (idKey) existingAIdxs[idKey] = newLast;
                    if (titleKey) existingAIdxs[titleKey] = newLast;
                  }
                });
              }

              // 6. Assets Sheet (Supports GOOGLEFINANCE formulas)
              var assetSheet = ss.getSheetByName("Assets");
              if (json.assets && json.assets.length > 0) {
                var astData = assetSheet.getDataRange().getValues();
                var existingAstIds = {};
                for (var ai = 1; ai < astData.length; ai++) {
                  var aIdKey = String(astData[ai][0] || "").trim().toLowerCase();
                  var aNameKey = String(astData[ai][1] || "").trim().toLowerCase();
                  if (aIdKey) existingAstIds[aIdKey] = ai + 1;
                  if (aNameKey) existingAstIds[aNameKey] = ai + 1;
                }
                json.assets.forEach(function(a) {
                  var aIdKey = String(a.assetId || "").trim().toLowerCase();
                  var aNameKey = String(a.assetName || "").trim().toLowerCase();
                  var targetRow = existingAstIds[aIdKey] || existingAstIds[aNameKey];
                  var formula = String(a.googleFinanceFormula || "").trim();
                  var rowValues = [
                    a.assetId || ("AST_" + Date.now()),
                    a.assetName || "",
                    a.category || "General",
                    a.livePrice || 0.0,
                    formula,
                    a.tickerSymbol || "",
                    a.lastUpdated || ""
                  ];
                  if (targetRow) {
                    assetSheet.getRange(targetRow, 1, 1, rowValues.length).setValues([rowValues]);
                    if (formula.indexOf("=") === 0) {
                      assetSheet.getRange(targetRow, 5).setFormula(formula);
                    }
                  } else {
                    assetSheet.appendRow(rowValues);
                    var newLastRow = assetSheet.getLastRow();
                    if (formula.indexOf("=") === 0) {
                      assetSheet.getRange(newLastRow, 5).setFormula(formula);
                    }
                    if (aIdKey) existingAstIds[aIdKey] = newLastRow;
                    if (aNameKey) existingAstIds[aNameKey] = newLastRow;
                  }
                });
              }

              // 7. SIP Transactions Sheet
              var sipSheet = ss.getSheetByName("SIP_Transactions");
              if (json.sip_transactions && json.sip_transactions.length > 0) {
                var sData = sipSheet.getDataRange().getValues();
                var existingTxnIds = {};
                for (var si = 1; si < sData.length; si++) {
                  var tIdKey = String(sData[si][0] || "").trim().toLowerCase();
                  if (tIdKey) existingTxnIds[tIdKey] = si + 1;
                }
                json.sip_transactions.forEach(function(st) {
                  var tIdKey = String(st.transactionId || "").trim().toLowerCase();
                  var targetRow = existingTxnIds[tIdKey];
                  var rowValues = [
                    st.transactionId || ("SIP_" + Date.now()),
                    st.memberId || "",
                    st.assetId || "",
                    st.type || "BUY",
                    st.amount || 0.0,
                    st.units || 0.0,
                    st.date || "",
                    st.remarks || ""
                  ];
                  if (targetRow) {
                    sipSheet.getRange(targetRow, 1, 1, rowValues.length).setValues([rowValues]);
                  } else {
                    sipSheet.appendRow(rowValues);
                    var newLastRow = sipSheet.getLastRow();
                    if (tIdKey) existingTxnIds[tIdKey] = newLastRow;
                  }
                });
              }

              return ContentService.createTextOutput(JSON.stringify({
                status: "SUCCESS",
                message: "All 7 Sheets updated successfully in Google Spreadsheet!"
              })).setMimeType(ContentService.MimeType.JSON);
            }

            function getOrCreateSheet(ss, name, headers, tabColor) {
              var sheet = ss.getSheetByName(name);
              if (!sheet) {
                sheet = ss.insertSheet(name);
              }
              if (tabColor) {
                try { sheet.setTabColor(tabColor); } catch(e) {}
              }
              if (sheet.getLastRow() === 0) {
                sheet.appendRow(headers);
                var headerRange = sheet.getRange(1, 1, 1, headers.length);
                headerRange.setFontWeight("bold");
                headerRange.setBackground(tabColor || "#D9EAD3");
                headerRange.setHorizontalAlignment("center");
                sheet.setFrozenRows(1);
              }
              return sheet;
            }
        """.trimIndent()
    }
}

