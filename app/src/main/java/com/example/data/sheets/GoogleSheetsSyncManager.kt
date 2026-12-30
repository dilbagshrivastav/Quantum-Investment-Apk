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
        webAppUrl: String,
        adminSessionToken: String
    ): SyncResult = withContext(Dispatchers.IO) {
        val urlValidation = validateWebAppUrl(webAppUrl)
        if (urlValidation != null) return@withContext SyncResult.Error(urlValidation)
        if (adminSessionToken.isBlank()) return@withContext SyncResult.Error("Administrator sign-in required.")
        try {
            val payload = JSONObject().apply {
                put("action", "INIT_ALL_SHEETS")
                put("sessionToken", adminSessionToken)
            }
            val request = Request.Builder().url(webAppUrl.trim())
                .header("Accept", "application/json")
                .post(payload.toString().toRequestBody("application/json; charset=utf-8".toMediaType()))
                .build()
            client.newCall(request).execute().use { response ->
                val body = response.body?.string().orEmpty()
                if (!response.isSuccessful || body.isBlank() || body.contains("<html", ignoreCase = true)) {
                    return@withContext SyncResult.Error("Could not initialize Google Sheets (HTTP ${response.code}).")
                }
                val json = JSONObject(body)
                if (json.optString("status") != "SUCCESS") {
                    return@withContext SyncResult.Error(json.optString("message", "Sheet initialization failed."))
                }
                SyncResult.Success(json.optString("message", "All 7 sheets verified and created."), 7)
            }
        } catch (e: Exception) {
            SyncResult.Error(e.localizedMessage ?: "Failed to initialize Google Sheets.")
        }
    }

    suspend fun fetchPaymentRecordsFromSheet(
        webAppUrl: String,
        adminSessionToken: String
    ): Result<List<PaymentSheetModel>> = withContext(Dispatchers.IO) {
        if (adminSessionToken.isBlank()) return@withContext Result.failure(Exception("Administrator sign-in required."))
        val dataResult = fetchDataFromSheet(webAppUrl, adminSessionToken)
        dataResult.fold(
            onSuccess = { json ->
                try {
                    val payments = json.optJSONArray("payments") ?: JSONArray()
                    val records = buildList {
                        for (i in 0 until payments.length()) {
                            val item = payments.optJSONObject(i) ?: continue
                            add(PaymentSheetModel(
                                installmentId = item.optLong("installmentId"),
                                planId = item.optLong("planId"),
                                memberId = item.optString("memberId"),
                                monthNumber = item.optInt("monthNumber"),
                                dueDate = item.optString("dueDate"),
                                amount = item.optDouble("amount"),
                                status = item.optString("status"),
                                paymentDate = item.optString("paymentDate"),
                                transactionNumber = item.optString("transactionNumber"),
                                remarks = item.optString("remarks")
                            ))
                        }
                    }
                    Result.success(records)
                } catch (e: Exception) {
                    Result.failure(e)
                }
            },
            onFailure = { Result.failure(it) }
        )
    }

    suspend fun fetchDataFromSheet(
        webAppUrl: String,
        adminSessionToken: String = ""
    ): Result<JSONObject> = withContext(Dispatchers.IO) {
        val urlValidation = validateWebAppUrl(webAppUrl)
        if (urlValidation != null) return@withContext Result.failure(Exception(urlValidation))
        if (adminSessionToken.isBlank()) return@withContext Result.failure(Exception("Administrator sign-in required."))
        try {
            val payload = JSONObject().apply {
                put("action", "GET_ALL_DATA")
                put("sessionToken", adminSessionToken)
            }
            val request = Request.Builder().url(webAppUrl.trim())
                .header("User-Agent", "QuantumInvestment-Android")
                .header("Accept", "application/json")
                .post(payload.toString().toRequestBody("application/json; charset=utf-8".toMediaType()))
                .build()
            client.newCall(request).execute().use { response ->
                val body = response.body?.string().orEmpty()
                if (!response.isSuccessful || body.isBlank() || body.contains("<html", ignoreCase = true)) {
                    return@withContext Result.failure(Exception("Google Sheets data request failed (HTTP ${response.code})."))
                }
                val json = JSONObject(body)
                if (json.optString("status") != "SUCCESS") {
                    return@withContext Result.failure(Exception(json.optString("message", "Google Sheets data request failed.")))
                }
                Result.success(json)
            }
        } catch (e: Exception) {
            Log.e(TAG, "Authenticated Google Sheets data fetch failed", e)
            Result.failure(e)
        }
    }

    suspend fun authenticateAdmin(
        webAppUrl: String,
        username: String,
        password: String
    ): Result<JSONObject> = withContext(Dispatchers.IO) {
        val urlValidation = validateWebAppUrl(webAppUrl)
        if (urlValidation != null) return@withContext Result.failure(Exception(urlValidation))
        if (password.isBlank()) return@withContext Result.failure(Exception("Admin password is required."))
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
        adminSessionToken: String,
        username: String,
        password: String
    ): Result<String> = withContext(Dispatchers.IO) {
        if (username.trim().length < 3 || password.length < 10) {
            return@withContext Result.failure(Exception("Admin username must be 3+ characters and password must be 10+ characters."))
        }
        postAdminAction(webAppUrl, adminSessionToken, "UPDATE_ADMIN_CREDENTIALS", JSONObject().apply {
            put("username", username.trim())
            put("password", password)
        })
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

    suspend fun submitRegistration(webAppUrl: String, name: String, mobile: String, invitationToken: String): Result<JSONObject> = withContext(Dispatchers.IO) {
        val urlValidation = validateWebAppUrl(webAppUrl)
        if (urlValidation != null) return@withContext Result.failure(Exception(urlValidation))
        if (name.trim().length < 2 || mobile.filter(Char::isDigit).length !in 10..15 || invitationToken.isBlank()) {
            return@withContext Result.failure(Exception("A valid name, mobile number and invitation link are required."))
        }
        try {
            val payload = JSONObject().apply {
                put("action", "SUBMIT_REGISTRATION")
                put("name", name.trim())
                put("mobile", mobile.filter(Char::isDigit))
                put("invitationToken", invitationToken.trim())
            }
            val request = Request.Builder().url(webAppUrl.trim())
                .header("Accept", "application/json")
                .post(payload.toString().toRequestBody("application/json; charset=utf-8".toMediaType()))
                .build()
            client.newCall(request).execute().use { response ->
                val body = response.body?.string().orEmpty()
                if (!response.isSuccessful || body.isBlank() || body.contains("<html", ignoreCase = true)) {
                    return@withContext Result.failure(Exception("Registration service unavailable (HTTP ${response.code})."))
                }
                val json = JSONObject(body)
                if (json.optString("status") != "SUCCESS") {
                    return@withContext Result.failure(Exception(json.optString("message", "Registration request failed.")))
                }
                Result.success(json)
            }
        } catch (e: Exception) {
            Log.e(TAG, "Invitation-only registration request failed", e)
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

    suspend fun logoutAdmin(webAppUrl: String, adminSessionToken: String): Result<String> =
        postAdminAction(webAppUrl, adminSessionToken, "LOGOUT_ADMIN", JSONObject())

    suspend fun deleteSheetRecord(
        webAppUrl: String,
        adminSessionToken: String,
        recordType: String,
        recordId: String
    ): Result<String> = postAdminAction(webAppUrl, adminSessionToken, "DELETE_RECORD", JSONObject().apply {
        put("recordType", recordType)
        put("recordId", recordId)
    })

    suspend fun deleteMember(
        webAppUrl: String,
        adminSessionToken: String,
        memberId: String
    ): Result<String> = postAdminAction(webAppUrl, adminSessionToken, "DELETE_MEMBER", JSONObject().apply {
        put("memberId", memberId)
    })

    suspend fun saveWinnerRecord(
        webAppUrl: String,
        adminSessionToken: String,
        winner: com.example.ui.viewmodel.WinnerModel,
        setActive: Boolean = true,
        originalMonthName: String = ""
    ): Result<String> {
        val fields = JSONObject().apply {
            put("originalMonthName", originalMonthName)
            put("winner", JSONObject().apply {
                put("memberId", winner.memberId)
                put("name", winner.name)
                put("monthName", winner.monthName)
                put("prizeAmount", winner.prizeAmount)
                put("dateAnnounced", winner.dateAnnounced)
                put("remarks", winner.remarks)
            })
            put("setActive", setActive)
        }
        return postAdminAction(webAppUrl, adminSessionToken, "UPSERT_WINNER", fields)
    }

    suspend fun payTradingCommission(
        webAppUrl: String, adminSessionToken: String, payment: JSONObject
    ): Result<String> = postAdminAction(
        webAppUrl, adminSessionToken, "PAY_TRADING_COMMISSION", JSONObject().put("payment", payment)
    )

    suspend fun saveTradingTrade(
        webAppUrl: String,
        adminSessionToken: String,
        trade: JSONObject
    ): Result<String> = postAdminAction(
        webAppUrl, adminSessionToken, "SAVE_TRADING_TRADE",
        JSONObject().put("trade", trade)
    )

    suspend fun recordSchemeCommission(
        webAppUrl: String, adminSessionToken: String, entry: JSONObject
    ): Result<String> = postAdminAction(
        webAppUrl, adminSessionToken, "RECORD_SCHEME_COMMISSION", JSONObject().put("entry", entry)
    )

    suspend fun paySchemeCommission(
        webAppUrl: String, adminSessionToken: String, entry: JSONObject
    ): Result<String> = postAdminAction(
        webAppUrl, adminSessionToken, "PAY_SCHEME_COMMISSION", JSONObject().put("entry", entry)
    )

    suspend fun saveSchemeRecord(
        webAppUrl: String,
        adminSessionToken: String,
        scheme: JSONObject
    ): Result<String> = postAdminAction(
        webAppUrl, adminSessionToken, "UPSERT_SCHEME",
        JSONObject().put("scheme", scheme)
    )

    suspend fun registrationAdminJsonAction(webAppUrl: String, adminSessionToken: String, action: String, fields: JSONObject = JSONObject()): Result<JSONObject> = withContext(Dispatchers.IO) {
        val urlValidation = validateWebAppUrl(webAppUrl)
        if (urlValidation != null) return@withContext Result.failure(Exception(urlValidation))
        if (adminSessionToken.isBlank()) return@withContext Result.failure(Exception("Main Admin sign-in required."))
        try {
            val payload = JSONObject(fields.toString()).apply {
                put("action", action)
                put("sessionToken", adminSessionToken)
            }
            val request = Request.Builder().url(webAppUrl.trim()).header("Accept", "application/json")
                .post(payload.toString().toRequestBody("application/json; charset=utf-8".toMediaType())).build()
            client.newCall(request).execute().use { response ->
                val body = response.body?.string().orEmpty()
                if (!response.isSuccessful || body.isBlank() || body.contains("<html", ignoreCase = true))
                    return@withContext Result.failure(Exception("Registration administration unavailable (HTTP ${response.code})."))
                val json = JSONObject(body)
                if (json.optString("status") != "SUCCESS")
                    return@withContext Result.failure(Exception(json.optString("message", "Registration operation failed.")))
                Result.success(json)
            }
        } catch (e: Exception) {
            Log.e(TAG, "Registration admin action failed: $action", e)
            Result.failure(e)
        }
    }

    private suspend fun postAdminAction(
        webAppUrl: String,
        adminSessionToken: String,
        action: String,
        fields: JSONObject
    ): Result<String> = withContext(Dispatchers.IO) {
        val urlValidation = validateWebAppUrl(webAppUrl)
        if (urlValidation != null) return@withContext Result.failure(Exception(urlValidation))
        if (adminSessionToken.isBlank()) return@withContext Result.failure(Exception("Administrator sign-in required."))
        try {
            val payload = JSONObject(fields.toString()).apply {
                put("action", action)
                put("sessionToken", adminSessionToken)
            }
            val request = Request.Builder().url(webAppUrl.trim())
                .header("Accept", "application/json")
                .post(payload.toString().toRequestBody("application/json; charset=utf-8".toMediaType()))
                .build()
            client.newCall(request).execute().use { response ->
                val body = response.body?.string().orEmpty()
                if (!response.isSuccessful || body.isBlank() || body.contains("<html", ignoreCase = true)) {
                    return@withContext Result.failure(Exception("Google Sheets operation failed (HTTP ${response.code})."))
                }
                val json = JSONObject(body)
                if (json.optString("status") != "SUCCESS") {
                    return@withContext Result.failure(Exception(json.optString("message", "Google Sheets operation failed.")))
                }
                Result.success(json.optString("message", "Google Sheets record updated."))
            }
        } catch (e: Exception) {
            Log.e(TAG, "Authenticated admin action failed: $action", e)
            Result.failure(e)
        }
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
            val uniquePlans = plans.associateBy { it.planId }.values.toList()
            // Preserve every installment by its primary database ID.
            val uniquePayments = installments.associateBy { it.installmentId }.values.toList()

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
    
    }

    suspend fun memberHealthAction(webAppUrl: String, memberToken: String, action: String, fields: JSONObject = JSONObject()): Result<JSONObject> =
        postHealthJson(webAppUrl, action, fields, memberToken, "")

    suspend fun adminHealthAction(webAppUrl: String, adminToken: String, action: String, fields: JSONObject = JSONObject()): Result<JSONObject> =
        postHealthJson(webAppUrl, action, fields, "", adminToken)

    private suspend fun postHealthJson(
        webAppUrl: String, action: String, fields: JSONObject, memberToken: String, adminToken: String
    ): Result<JSONObject> = withContext(Dispatchers.IO) {
        val invalid = validateWebAppUrl(webAppUrl)
        if (invalid != null) return@withContext Result.failure(Exception(invalid))
        if (memberToken.isBlank() && adminToken.isBlank()) return@withContext Result.failure(Exception("A valid signed-in session is required."))
        try {
            val payload = JSONObject(fields.toString()).apply {
                put("action", action)
                if (memberToken.isNotBlank()) put("memberSessionToken", memberToken)
                if (adminToken.isNotBlank()) put("sessionToken", adminToken)
            }
            val request = Request.Builder().url(webAppUrl.trim())
                .header("Accept", "application/json")
                .post(payload.toString().toRequestBody("application/json; charset=utf-8".toMediaType()))
                .build()
            client.newCall(request).execute().use { response ->
                val body = response.body?.string().orEmpty()
                if (!response.isSuccessful || body.isBlank() || body.contains("<html", ignoreCase = true)) {
                    return@withContext Result.failure(Exception("Health service request failed."))
                }
                val json = JSONObject(body)
                if (json.optString("status") != "SUCCESS") {
                    return@withContext Result.failure(Exception(json.optString("message", "Health service request failed.")))
                }
                Result.success(json)
            }
        } catch (e: Exception) {
            Log.e(TAG, "Health action failed: " + action, e)
            Result.failure(e)
        }
    }

}

