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
        val SAMPLE_APPS_SCRIPT_CODE = """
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
            
                // All privileged reads and writes must use POST with a server-issued admin session.
                if (e && e.parameter && (e.parameter.data || e.parameter.action)) {
                  return jsonResponse({status:"ERROR", code:"POST_REQUIRED", message:"Use the authenticated POST endpoint."});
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
                // Every administrative read/write below this point requires a valid server session.
                if (!isValidAdminSession(request.sessionToken)) {
                  return jsonResponse({status:"ERROR", code:"AUTH_REQUIRED", message:"Administrator sign-in required."});
                }
                if (request.action === "LOGOUT_ADMIN") {
                  CacheService.getScriptCache().remove("qi_admin_session_" + String(request.sessionToken || ""));
                  return jsonResponse({status:"SUCCESS", message:"Admin session closed."});
                }
                if (request.action === "UPSERT_WINNER") return upsertWinnerRecord(request);
                if (request.action === "UPSERT_SCHEME") return upsertSchemeRecord(request);
                if (request.action === "SAVE_TRADING_TRADE") return saveTradingTrade(request);
    if (request.action === "RECORD_SCHEME_COMMISSION") return recordSchemeCommission(request);
    if (request.action === "PAY_SCHEME_COMMISSION") return paySchemeCommission(request);
    if (request.action === "PAY_TRADING_COMMISSION") return payTradingCommission(request);
                if (request.action === "GET_ALL_DATA") return jsonResponse(getAllDataForAdmin(SpreadsheetApp.getActiveSpreadsheet()));
                if (request.action === "INIT_ALL_SHEETS") {
                  ensureAll7SheetsExist(SpreadsheetApp.getActiveSpreadsheet());
                  return jsonResponse({status:"SUCCESS", message:"All Quantum Investment sheets created and verified successfully."});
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
              var key = "admin_login_" + Utilities.base64EncodeWebSafe(Utilities.computeDigest(Utilities.DigestAlgorithm.SHA_256, savedUser.toLowerCase())).substring(0, 40);
              var attempts = Number(cache.get(key) || "0");
              if (attempts >= 5) return jsonResponse({status:"ERROR", message:"Too many admin login attempts. Try again in 15 minutes."});
              var digest = Utilities.computeDigest(Utilities.DigestAlgorithm.SHA_256, salt + ":" + password, Utilities.Charset.UTF_8);
              var suppliedHash = Utilities.base64Encode(digest);
              if (!username || username.toLowerCase() !== savedUser.toLowerCase() || suppliedHash !== savedHash) {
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
              } else if (type === "SCHEME") {
                sheetName = "Schemes";
                column = 1;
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
            
            function upsertWinnerRecord(request) {
              ensureAll7SheetsExist(SpreadsheetApp.getActiveSpreadsheet());
              var w = request.winner || {};
              var memberId = String(w.memberId || "").trim();
              var name = String(w.name || "").trim();
              var monthName = String(w.monthName || "").trim();
              var prizeAmount = String(w.prizeAmount || "").trim();
              var dateAnnounced = String(w.dateAnnounced || "").trim();
              var remarks = String(w.remarks || "").trim();
              if (!memberId || !name || !monthName || !prizeAmount) {
                return jsonResponse({status:"ERROR", message:"Member ID, winner name, draw/month and prize amount are required."});
              }
              var sheet = SpreadsheetApp.getActiveSpreadsheet().getSheetByName("Winners");
              if (!sheet) return jsonResponse({status:"ERROR", message:"Winners sheet is missing. Initialize sheets first."});
              var rows = sheet.getDataRange().getValues();
              var targetRow = -1;
              var originalMonth = String(request.originalMonthName || "").trim();
              for (var i = rows.length - 1; i >= 1; i--) {
                var existingMonth = String(rows[i][2] || "").trim();
                if (existingMonth.toLowerCase() === monthName.toLowerCase()) targetRow = i + 1;
                if (originalMonth && originalMonth.toLowerCase() !== monthName.toLowerCase() && existingMonth.toLowerCase() === originalMonth.toLowerCase()) {
                  sheet.deleteRow(i + 1);
                  if (targetRow > i + 1) targetRow--;
                }
              }
              if (request.setActive === true) {
                var currentRows = sheet.getDataRange().getValues();
                for (var j = 1; j < currentRows.length; j++) sheet.getRange(j + 1, 7).setValue(false);
              }
              var row = [memberId, name, monthName, prizeAmount, dateAnnounced || new Date().toLocaleDateString("en-GB"), remarks, request.setActive === false ? "FALSE" : "TRUE"];
              if (targetRow > 0) sheet.getRange(targetRow, 1, 1, row.length).setValues([row]);
              else sheet.appendRow(row);
              return jsonResponse({status:"SUCCESS", message:"Winner saved to Google Sheet."});
            }
            
            function upsertSchemeRecord(request) {
              ensureAll7SheetsExist(SpreadsheetApp.getActiveSpreadsheet());
              var item = request.scheme || {};
              var schemeId = String(item.schemeId || "").trim();
              var name = String(item.name || "").trim();
              var monthlyAmount = Number(item.monthlyAmount);
              var durationMonths = Number(item.durationMonths);
              var expectedReturn = Number(item.expectedReturn || 0);
              var description = String(item.description || "").trim();
              var status = String(item.status || "Active").trim();
              if (!name || !isFinite(monthlyAmount) || monthlyAmount <= 0 || !isFinite(durationMonths) || durationMonths < 1 || durationMonths > 600 || !isFinite(expectedReturn) || expectedReturn < 0 || expectedReturn > 1000) {
                return jsonResponse({status:"ERROR", message:"Enter a scheme name, valid monthly amount, duration (1-600 months) and expected return (0-1000%)."});
              }
              if (!schemeId) schemeId = "SCH_" + Utilities.getUuid();
              var sheet = SpreadsheetApp.getActiveSpreadsheet().getSheetByName("Schemes");
              if (!sheet) return jsonResponse({status:"ERROR", message:"Schemes sheet is missing. Initialize sheets first."});
              var rows = sheet.getDataRange().getValues();
              var targetRow = -1;
              for (var i = 1; i < rows.length; i++) {
                if (String(rows[i][0] || "").trim() === schemeId) { targetRow = i + 1; break; }
              }
              var created = targetRow > 0 ? (rows[targetRow - 1][7] || "") : new Date().toLocaleDateString("en-GB");
              var values = [schemeId, name, monthlyAmount, durationMonths, expectedReturn, description, status, created];
              if (targetRow > 0) sheet.getRange(targetRow, 1, 1, values.length).setValues([values]);
              else sheet.appendRow(values);
              return jsonResponse({status:"SUCCESS", message:"Scheme saved to Google Sheet.", schemeId:schemeId});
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
                    sip_transactions: sipList,
                    schemes: getSchemeList(ss),
                    tradingTrades: getTradingTradeList(ss),
                    tradingCommissions: getTradingCommissionList(ss),
                    schemeCommissions: getSchemeCommissionList(ss)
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
              if (!identifier || pin.length < 4) {
                return jsonResponse({status:"ERROR", message:"A valid Member ID and PIN of at least 4 characters are required."});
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
                var mobile = String(row[mobIdx] || "").replace(/\s/g, "");
                var status = String(row[statusIdx] || "Active").trim().toLowerCase();
                var mobileDigits = String(row[mobIdx] || "").replace(/\D/g, "");
                var identifierDigits = identifier.replace(/\D/g, "");
                var normalizeMemberId = function(value) { return String(value || "").toLowerCase().replace(/\s+/g, "").replace(/-/g, "").replace(/^qi/, ""); };
                var idMatch = normalizeMemberId(identifier) === normalizeMemberId(memberId) && normalizeMemberId(memberId) !== "admin001";
                var mobileMatch = identifierDigits.length >= 10 && mobileDigits.length >= 10 &&
                  identifierDigits.slice(-10) === mobileDigits.slice(-10);
                var nameMatch = identifier === name.toLowerCase() && name.length > 0;
                if ((idMatch || mobileMatch || nameMatch) &&
                    String(row[pinIdx] || "").trim() === pin &&
                    status !== "inactive" && status !== "blocked") {
                  if (matched) {
                    cache.put(throttleKey, String(attempts + 1), 900);
                    return jsonResponse({status:"ERROR", code:"AMBIGUOUS_NAME", message:"This name matches more than one member. Please use your Member ID or registered mobile number."});
                  }
                  matched = {
                    memberId: memberId,
                    name: name,
                    mobile: String(row[mobIdx] || "").trim(),
                    sponsorId: String(row[findHeaderIndex(headers, ["sponsorid", "referralid", "sponsor", "referral", "refral", "स्पॉन्सर", "रेफरल"], 3)] || "").trim(),
                    joiningDate: String(row[findHeaderIndex(headers, ["joiningdate", "date", "दिनांक", "तारीख"], 4)] || "").trim(),
                    status: String(row[statusIdx] || "Active").trim(),
                    photoUri: String(row[photoIdx] || "").trim()
                  };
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
            
              var sharedData = getAllDataForAdmin(ss);
              var memberSipTransactions = (sharedData.sip_transactions || []).filter(function(item) {
                return String(item.memberId || "").trim().toLowerCase() === matched.memberId.toLowerCase();
              });
              var memberTradingTrades = (sharedData.tradingTrades || []).filter(function(item) {
                return String(item.memberId || "").trim().toLowerCase() === matched.memberId.toLowerCase()
                  || String(item.clientId || "").trim().toLowerCase() === matched.memberId.toLowerCase();
              });
              var memberTradingCommissions = (sharedData.tradingCommissions || []).filter(function(item) {
                return String(item.referrerMemberId || "").trim().toLowerCase() === matched.memberId.toLowerCase();
              });
              var memberSchemeCommissions = (sharedData.schemeCommissions || []).filter(function(item) {
                return String(item.memberId || "").trim().toLowerCase() === matched.memberId.toLowerCase();
              });
              return jsonResponse({
                status:"SUCCESS",
                authenticated:true,
                members:[matched],
                plans:plans,
                payments:payments,
                installments:payments,
                winners:sharedData.winners || [],
                announcements:sharedData.announcements || [],
                assets:sharedData.assets || [],
                sip_transactions:memberSipTransactions,
                tradingTrades:memberTradingTrades,
                tradingCommissions:memberTradingCommissions,
                schemeCommissions:memberSchemeCommissions
              });
            }
            
            function getTradingTradeList(ss) {
              var sheet = ss.getSheetByName("Trading_Transactions");
              var values = sheet ? sheet.getDataRange().getValues() : [];
              var list = [];
              for (var i = 1; i < values.length; i++) {
                var r = values[i];
                if (r[0]) list.push({
                  tradeId:String(r[0]), clientId:String(r[1] || ""), clientName:String(r[2] || ""),
                  memberId:String(r[3] || ""), referralMemberId:String(r[4] || ""),
                  grossProfit:Number(r[5] || 0), tradingCharges:Number(r[6] || 0), netProfit:Number(r[7] || 0),
                  clientShare:Number(r[8] || 0), managementFee:Number(r[9] || 0), referralPool:Number(r[10] || 0),
                  quantumRetainedFee:Number(r[11] || 0), tradeDate:String(r[12] || ""), remarks:String(r[13] || "")
                });
              }
              return list.reverse();
            }
            
            function getTradingCommissionList(ss) {
              var sheet = ss.getSheetByName("Trading_Commissions");
              var values = sheet ? sheet.getDataRange().getValues() : [];
              var list = [];
              for (var i = 1; i < values.length; i++) {
                var r = values[i];
                if (r[0]) list.push({
                  commissionId:String(r[0]), tradeId:String(r[1] || ""), clientId:String(r[2] || ""),
                  referrerMemberId:String(r[3] || ""), level:Number(r[4] || 0), poolSharePercent:Number(r[5] || 0),
                  commissionAmount:Number(r[6] || 0), status:String(r[7] || "Pending"), date:String(r[8] || ""), paidDate:String(r[9] || ""), paymentMethod:String(r[10] || ""), transactionNumber:String(r[11] || "")
                });
              }
              return list.reverse();
            }
            
            function getSchemeCommissionList(ss) {
              var sheet = ss.getSheetByName("Scheme_Commissions");
              var values = sheet ? sheet.getDataRange().getValues() : [];
              var list = [];
              for (var i = 1; i < values.length; i++) {
                var r = values[i];
                if (r[0]) list.push({
                  entryId:String(r[0]), memberId:String(r[1] || ""), amount:Number(r[2] || 0),
                  entryType:String(r[3] || ""), date:String(r[4] || ""),
                  paymentMethod:String(r[5] || ""), transactionNumber:String(r[6] || ""), remarks:String(r[7] || "")
                });
              }
              return list.reverse();
            }

            function recordSchemeCommission(request) {
              var p = request.entry || {};
              var memberId = String(p.memberId || "").trim();
              var amount = Number(p.amount);
              if (!memberId || !isFinite(amount) || amount <= 0) return jsonResponse({status:"ERROR", message:"Member ID and a positive earned commission amount are required."});
              var ss = SpreadsheetApp.getActiveSpreadsheet();
              ensureAll7SheetsExist(ss);
              var membersSheet = ss.getSheetByName("Members");
              var memberRows = membersSheet ? membersSheet.getDataRange().getValues() : [];
              var memberFound = false;
              for (var mi = 1; mi < memberRows.length; mi++) if (String(memberRows[mi][0] || "").trim().toLowerCase() === memberId.toLowerCase()) { memberFound = true; break; }
              if (!memberFound) return jsonResponse({status:"ERROR", message:"Member ID was not found in the Members sheet."});
              var sheet = ss.getSheetByName("Scheme_Commissions");
              var entryId = "SC_EARN_" + Utilities.getUuid();
              sheet.appendRow([entryId, memberId, amount, "EARNED", String(p.date || new Date().toLocaleDateString("en-GB")), "", "", String(p.remarks || "")]);
              return jsonResponse({status:"SUCCESS", message:"Scheme commission earned entry saved.", entryId:entryId});
            }

            function paySchemeCommission(request) {
              var p = request.entry || {};
              var memberId = String(p.memberId || "").trim();
              var amount = Number(p.amount);
              if (!memberId || !isFinite(amount) || amount <= 0) return jsonResponse({status:"ERROR", message:"Member ID and a positive payout amount are required."});
              var ss = SpreadsheetApp.getActiveSpreadsheet();
              ensureAll7SheetsExist(ss);
              var sheet = ss.getSheetByName("Scheme_Commissions");
              var rows = sheet.getDataRange().getValues();
              var earned = 0, paid = 0;
              for (var i = 1; i < rows.length; i++) {
                if (String(rows[i][1] || "").trim() === memberId) {
                  if (String(rows[i][3] || "").toUpperCase() === "EARNED") earned += Number(rows[i][2] || 0);
                  if (String(rows[i][3] || "").toUpperCase() === "PAID") paid += Number(rows[i][2] || 0);
                }
              }
              var pending = earned - paid;
              if (amount > pending + 0.0001) return jsonResponse({status:"ERROR", message:"Payout exceeds the pending scheme commission balance of " + pending + "."});
              var entryId = "SC_PAY_" + Utilities.getUuid();
              sheet.appendRow([entryId, memberId, amount, "PAID", String(p.date || new Date().toLocaleDateString("en-GB")), String(p.paymentMethod || ""), String(p.transactionNumber || ""), String(p.remarks || "")]);
              return jsonResponse({status:"SUCCESS", message:"Scheme commission payout recorded in Google Sheets.", entryId:entryId});
            }

            function payTradingCommission(request) {
              var p = request.payment || {};
              var commissionId = String(p.commissionId || "").trim();
              var method = String(p.paymentMethod || "").trim();
              var txn = String(p.transactionNumber || "").trim();
              var date = String(p.paidDate || new Date().toLocaleDateString("en-GB"));
              if (!commissionId || !method) return jsonResponse({status:"ERROR", message:"Commission ID and payment method are required."});
              var sheet = SpreadsheetApp.getActiveSpreadsheet().getSheetByName("Trading_Commissions");
              if (!sheet || sheet.getLastRow() < 2) return jsonResponse({status:"ERROR", message:"Trading commission record was not found."});
              var values = sheet.getDataRange().getValues();
              for (var i = 1; i < values.length; i++) {
                if (String(values[i][0] || "").trim() === commissionId) {
                  if (String(values[i][7] || "").toLowerCase() === "paid") return jsonResponse({status:"ERROR", message:"This trading commission is already marked as paid."});
                  sheet.getRange(i + 1, 8).setValue("Paid");
                  sheet.getRange(i + 1, 10, 1, 3).setValues([[date, method, txn]]);
                  return jsonResponse({status:"SUCCESS", message:"Trading commission payout marked as paid in Google Sheets."});
                }
              }
              return jsonResponse({status:"ERROR", message:"Trading commission record was not found."});
            }

            function saveTradingTrade(request) {
              var t = request.trade || {};
              var clientId = String(t.clientId || "").trim();
              var clientName = String(t.clientName || "").trim();
              var memberId = String(t.memberId || "").trim();
              var referralId = String(t.referralMemberId || "").trim();
              var gross = Number(t.grossProfit);
              var charges = Number(t.tradingCharges || 0);
              var date = String(t.tradeDate || new Date().toLocaleDateString("en-GB"));
              var remarks = String(t.remarks || "").trim();
              if (!clientId || !clientName || !memberId || !isFinite(gross) || gross < 0 || !isFinite(charges) || charges < 0 || charges > gross) {
                return jsonResponse({status:"ERROR", message:"Enter client ID, client name, a valid Sheet Member ID, and valid gross profit and charges. Charges cannot exceed gross profit."});
              }
              var ss = SpreadsheetApp.getActiveSpreadsheet();
              ensureAll7SheetsExist(ss);
              var net = gross - charges;
              var clientShare = net * 0.80;
              var managementFee = net * 0.20;
              var referralPool = managementFee * 0.50;
              var tradeId = "TRD_" + Utilities.getUuid();
            
              var referralIds = [];
              var currentId = referralId;
              var memberSheet = ss.getSheetByName("Members");
              var memberRows = memberSheet.getDataRange().getValues();
              var headers = memberRows[0] || [];
              var idIdx = findHeaderIndex(headers, ["memberid", "id", "memberno"], 0);
              var sponsorIdx = findHeaderIndex(headers, ["sponsorid", "referralid", "sponsor", "referral"], 3);
              var clientMemberExists = false;
              for (var cm = 1; cm < memberRows.length; cm++) {
                if (String(memberRows[cm][idIdx] || "").trim().toLowerCase() === memberId.toLowerCase()) { clientMemberExists = true; break; }
              }
              if (!clientMemberExists) return jsonResponse({status:"ERROR", message:"Client Member ID was not found in the Members sheet."});
              for (var level = 1; level <= 3 && currentId; level++) {
                var found = null;
                for (var mi = 1; mi < memberRows.length; mi++) {
                  if (String(memberRows[mi][idIdx] || "").trim().toLowerCase() === currentId.toLowerCase()) {
                    found = memberRows[mi];
                    break;
                  }
                }
                if (!found) break;
                referralIds.push({memberId:currentId, level:level});
                currentId = String(found[sponsorIdx] || "").trim();
              }
            
              var rates = [50, 30, 20];
              var commissionTotal = 0;
              var commissionSheet = ss.getSheetByName("Trading_Commissions");
              for (var ri = 0; ri < referralIds.length; ri++) {
                var amount = referralPool * rates[ri] / 100;
                commissionTotal += amount;
                commissionSheet.appendRow(["COM_" + Utilities.getUuid(), tradeId, clientId, referralIds[ri].memberId, referralIds[ri].level, rates[ri], amount, "Pending", date]);
              }
              var retainedFee = managementFee - commissionTotal;
              var tradeSheet = ss.getSheetByName("Trading_Transactions");
              tradeSheet.appendRow([tradeId, clientId, clientName, memberId, referralId, gross, charges, net, clientShare, managementFee, referralPool, retainedFee, date, remarks]);
            
              return jsonResponse({
                status:"SUCCESS", message:"Trading profit split and referral commissions saved to Google Sheets.",
                trade:{tradeId:tradeId, grossProfit:gross, tradingCharges:charges, netProfit:net, clientShare:clientShare, managementFee:managementFee, referralPool:referralPool, quantumRetainedFee:retainedFee}
              });
            }
            
            function getSchemeList(ss) {
              var sheet = ss.getSheetByName("Schemes");
              var values = sheet ? sheet.getDataRange().getValues() : [];
              var list = [];
              for (var i = 1; i < values.length; i++) {
                var row = values[i];
                if (row[0] && row[1]) list.push({
                  schemeId:String(row[0]), name:String(row[1]), monthlyAmount:Number(row[2] || 0),
                  durationMonths:Number(row[3] || 0), expectedReturn:Number(row[4] || 0),
                  description:String(row[5] || ""), status:String(row[6] || "Active")
                });
              }
              return list;
            }
            
            function processSyncData(ss, rawData) {
              var json = JSON.parse(rawData);
            
              // 1. Members Sheet
              var mSheet = ss.getSheetByName("Members");
              if (json.members && json.members.length > 0) {
                var mData = mSheet.getDataRange().getValues();
                var existingIds = {};
                for (var i = 1; i < mData.length; i++) {
                  var idKey = String(mData[i][0] || "").trim().toLowerCase();
                  if (idKey) existingIds[idKey] = i + 1;
                }
            
                json.members.forEach(function(m) {
                  var mId = String(m.memberId || "").trim();
                  var idKey = mId.toLowerCase();
                  var targetRow = existingIds[idKey];
                  var existingPin = targetRow ? String(mSheet.getRange(targetRow, 6).getValue() || "") : "";
                  var rowValues = [
                    mId,
                    m.name || "",
                    m.mobile || "",
                    m.sponsorId || "",
                    m.joiningDate || "",
                    m.passwordPin || existingPin,
                    m.status || "Active",
                    m.photoUri || ""
                  ];
            
                  if (targetRow) {
                    mSheet.getRange(targetRow, 1, 1, rowValues.length).setValues([rowValues]);
                  } else {
                    mSheet.appendRow(rowValues);
                    existingIds[idKey] = mSheet.getLastRow();
                  }
                });
              }
            
              // 2. Plans Sheet
              var planSheet = ss.getSheetByName("Plans");
              if (json.plans && json.plans.length > 0) {
                var pData = planSheet.getDataRange().getValues();
                var existingPlanRowsById = Object.create(null);
                var existingPlanRowsByComposite = Object.create(null);
                for (var j = 1; j < pData.length; j++) {
                  if (pData[j][1] && pData[j][2]) {
                    var key = String(pData[j][1]).trim() + "_" + String(pData[j][2]).trim();
                    if (!existingPlanRowsByComposite[key]) existingPlanRowsByComposite[key] = [];
                    existingPlanRowsByComposite[key].push(j + 1);
                  }
                  if (pData[j][0]) {
                    existingPlanRowsById[String(pData[j][0]).trim()] = j + 1;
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
            
                  var targetRow = pId ? existingPlanRowsById[pId] : null;
                  if (!targetRow && !pId) {
                    var matchingPlanRows = existingPlanRowsByComposite[pKey] || [];
                    if (matchingPlanRows.length === 1) targetRow = matchingPlanRows[0];
                  }
                  if (targetRow) {
                    planSheet.getRange(targetRow, 1, 1, rowValues.length).setValues([rowValues]);
                  } else {
                    planSheet.appendRow(rowValues);
                    var newPlanRow = planSheet.getLastRow();
                    if (pId) existingPlanRowsById[pId] = newPlanRow;
                    if (!existingPlanRowsByComposite[pKey]) existingPlanRowsByComposite[pKey] = [];
                    existingPlanRowsByComposite[pKey].push(newPlanRow);
                  }
                });
              }
            
              // 3. Payments Sheet
              var paySheet = ss.getSheetByName("Payments");
              if (json.installments && json.installments.length > 0) {
                var payData = paySheet.getDataRange().getValues();
                var existingInstRowsById = Object.create(null);
                var existingInstRowsByComposite = Object.create(null);
                for (var k = 1; k < payData.length; k++) {
                  if (payData[k][1] && payData[k][2] && payData[k][3]) {
                    var instKey = String(payData[k][2]).trim() + "_" + String(payData[k][1]).trim() + "_" + String(payData[k][3]).trim();
                    if (!existingInstRowsByComposite[instKey]) existingInstRowsByComposite[instKey] = [];
                    existingInstRowsByComposite[instKey].push(k + 1);
                  }
                  if (payData[k][0]) {
                    existingInstRowsById[String(payData[k][0]).trim()] = k + 1;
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
            
                  var targetRow = instId ? existingInstRowsById[instId] : null;
                  if (!targetRow && !instId) {
                    var matchingInstRows = existingInstRowsByComposite[instKey] || [];
                    if (matchingInstRows.length === 1) targetRow = matchingInstRows[0];
                  }
                  if (targetRow) {
                    paySheet.getRange(targetRow, 1, 1, rowValues.length).setValues([rowValues]);
                  } else {
                    paySheet.appendRow(rowValues);
                    var newInstRow = paySheet.getLastRow();
                    if (instId) existingInstRowsById[instId] = newInstRow;
                    if (!existingInstRowsByComposite[instKey]) existingInstRowsByComposite[instKey] = [];
                    existingInstRowsByComposite[instKey].push(newInstRow);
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
            
            function ensureAll7SheetsExist(ss) {
              getOrCreateSheet(ss, "Members", ["Member ID", "Name", "Mobile", "Sponsor ID", "Joining Date", "Password / PIN", "Status", "Photo URI"], "#D9EAD3");
              getOrCreateSheet(ss, "Plans", ["Plan ID", "Member ID", "Plan #", "Monthly Amount", "Duration (Months)", "Start Date", "Expected Completion", "Status"], "#CFE2F3");
              getOrCreateSheet(ss, "Payments", ["Installment ID", "Plan ID", "Member ID", "Month #", "Due Date", "Amount Paid", "Status", "Payment Date", "Txn Number", "Remarks"], "#FFF2CC");
              getOrCreateSheet(ss, "Winners", ["Member ID", "Name", "Month", "Prize Amount", "Announced Date", "Remarks", "Is Active Winner"], "#FCE5CD");
              getOrCreateSheet(ss, "Announcements", ["Announcement ID", "Title", "Message", "Date Posted", "Category", "Is Active", "Must Acknowledge", "Author"], "#EAD1DC");
              getOrCreateSheet(ss, "Assets", ["Asset ID", "Asset Name", "Category", "Live Price (₹)", "GOOGLEFINANCE Formula", "Ticker Symbol", "Last Updated"], "#D0E0E3");
              getOrCreateSheet(ss, "SIP_Transactions", ["Transaction ID", "Member ID", "Asset ID", "Type", "Amount (₹)", "Units", "Date", "Remarks"], "#E6B8AF");
              getOrCreateSheet(ss, "Schemes", ["Scheme ID", "Scheme Name", "Monthly Amount", "Duration (Months)", "Expected Return (%)", "Description", "Status", "Created Date"], "#D9D2E9");
              getOrCreateSheet(ss, "Trading_Transactions", ["Trade ID", "Client ID", "Client Name", "Member ID", "Referral Member ID", "Gross Profit", "Trading Charges", "Net Profit", "Client Share 80%", "Management Fee 20%", "Referral Pool", "Quantum Retained Fee", "Trade Date", "Remarks"], "#C9DAF8");
              getOrCreateSheet(ss, "Trading_Commissions", ["Commission ID", "Trade ID", "Client ID", "Referrer Member ID", "Level", "Pool Share (%)", "Commission Amount", "Status", "Date"], "#D9EAD3");
              var tradingCommissionSheet = ss.getSheetByName("Trading_Commissions");
              if (tradingCommissionSheet.getLastColumn() < 12) tradingCommissionSheet.getRange(1, 1, 1, 12).setValues([["Commission ID", "Trade ID", "Client ID", "Referrer Member ID", "Level", "Pool Share (%)", "Commission Amount", "Status", "Date", "Paid Date", "Payment Method", "Transaction Number"]]);
              getOrCreateSheet(ss, "Scheme_Commissions", ["Entry ID", "Member ID", "Amount", "Entry Type", "Date", "Payment Method", "Transaction Number", "Remarks"], "#FCE5CD");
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
            
            function findHeaderIndex(headers, aliases, defaultIdx) {
              if (!headers || !headers.length) return defaultIdx;
              for (var i = 0; i < headers.length; i++) {
                var h = String(headers[i] || "").toLowerCase().replace(/[^a-z0-9]/g, "");
                for (var a = 0; a < aliases.length; a++) {
                  var alias = String(aliases[a] || "").toLowerCase().replace(/[^a-z0-9]/g, "");
                  // Ignore non-Latin aliases after normalization; an empty alias matches every header.
                  if (alias && h.indexOf(alias) !== -1) {
                    return i;
                  }
                }
              }
              return defaultIdx;
            }
        """.trimIndent()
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

