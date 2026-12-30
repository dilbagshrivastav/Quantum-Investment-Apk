package com.example.ui.viewmodel

import android.app.Application
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.db.*
import com.example.data.repository.QuantumRepository
import com.example.data.sheets.GoogleSheetsSyncManager
import com.example.data.sheets.SyncResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

data class RegistrationRequestModel(val requestId: String, val name: String, val mobile: String, val submittedAt: String, val status: String = "Pending")

data class WinnerModel(
    val id: Long = System.currentTimeMillis(),
    val memberId: String,
    val name: String,
    val monthName: String,
    val prizeAmount: String,
    val dateAnnounced: String,
    val remarks: String = "Committee Lucky Draw Winner"
)

data class SchemeModel(
    val schemeId: String = "",
    val name: String,
    val monthlyAmount: Double,
    val durationMonths: Int,
    val expectedReturn: Double = 0.0,
    val description: String = "",
    val status: String = "Active"
)

data class TradingTradeModel(
    val tradeId: String,
    val clientId: String,
    val clientName: String,
    val memberId: String,
    val referralMemberId: String,
    val grossProfit: Double,
    val tradingCharges: Double,
    val netProfit: Double,
    val clientShare: Double,
    val managementFee: Double,
    val referralPool: Double,
    val quantumRetainedFee: Double,
    val tradeDate: String,
    val remarks: String
)

data class TradingCommissionModel(
    val commissionId: String,
    val tradeId: String,
    val clientId: String,
    val referrerMemberId: String,
    val level: Int,
    val poolSharePercent: Double,
    val commissionAmount: Double,
    val status: String,
    val date: String,
    val paidDate: String = "",
    val paymentMethod: String = "",
    val transactionNumber: String = "",
    val paidAmount: Double = 0.0,
    val balanceAmount: Double = 0.0
)

data class SchemeCommissionModel(
    val entryId: String,
    val memberId: String,
    val amount: Double,
    val entryType: String,
    val date: String,
    val paymentMethod: String = "",
    val transactionNumber: String = "",
    val remarks: String = ""
)

data class AnnouncementModel(
    val id: String = java.util.UUID.randomUUID().toString(),
    val title: String,
    val message: String,
    val datePosted: String,
    val category: String = "Notice", // "Notice", "LuckyDraw", "Payment", "Urgent", "General"
    val isActive: Boolean = true,
    val mustAcknowledgeOnLogin: Boolean = true,
    val author: String = "Qurratulain Committee"
)


data class HealthProfile(
    val age: Int = 0, val heightCm: Double = 0.0, val weightKg: Double = 0.0,
    val targetWeightKg: Double = 0.0, val fitnessGoal: String = "",
    val activityLevel: String = ""
)
data class HealthEntry(
    val recordId: String, val entryDate: String, val category: String, val activity: String,
    val value: Double, val unit: String, val durationMinutes: Int, val details: String
)
data class HealthAdminOverview(
    val registeredMembers: Int = 0, val activeToday: Int = 0,
    val active7Days: Int = 0, val active30Days: Int = 0, val entriesToday: Int = 0
)

class QuantumViewModel(application: Application) : AndroidViewModel(application) {

    private val db = AppDatabase.getDatabase(application, viewModelScope)
    val repository = QuantumRepository(
        db.memberDao(),
        db.planDao(),
        db.installmentDao(),
        db.googleSheetConfigDao(),
        db.repaymentDao(),
        db.auditLogDao(),
        db.assetDao(),
        db.sipTransactionDao()
    )
    private val syncManager = GoogleSheetsSyncManager()

    // Auth & Session
    private val _currentUser = MutableStateFlow<MemberEntity?>(null)
    val currentUser: StateFlow<MemberEntity?> = _currentUser.asStateFlow()

    private val _isAdminLoggedIn = MutableStateFlow(false)
    val isAdminLoggedIn: StateFlow<Boolean> = _isAdminLoggedIn.asStateFlow()

    private val _loginError = MutableStateFlow<String?>(null)
    val loginError: StateFlow<String?> = _loginError.asStateFlow()

    private val _language = MutableStateFlow("en") // "en" or "hi"
    val language: StateFlow<String> = _language.asStateFlow()

    private val _appTheme = MutableStateFlow("Navy") // Existing color palette
    private val _appDesign = MutableStateFlow("Premium Corporate")
    val appDesign: StateFlow<String> = _appDesign.asStateFlow()
    val appTheme: StateFlow<String> = _appTheme.asStateFlow()

    private val _isDarkMode = MutableStateFlow(false)
    val isDarkMode: StateFlow<Boolean> = _isDarkMode.asStateFlow()

    private val _healthProfile = MutableStateFlow(HealthProfile())
    val healthProfile: StateFlow<HealthProfile> = _healthProfile.asStateFlow()
    private val _healthEntries = MutableStateFlow<List<HealthEntry>>(emptyList())
    val healthEntries: StateFlow<List<HealthEntry>> = _healthEntries.asStateFlow()
    private val _healthMessage = MutableStateFlow("")
    val healthMessage: StateFlow<String> = _healthMessage.asStateFlow()
    private val _healthAdminOverview = MutableStateFlow(HealthAdminOverview())
    val healthAdminOverview: StateFlow<HealthAdminOverview> = _healthAdminOverview.asStateFlow()
    private val _healthAdminMemberEntries = MutableStateFlow<List<HealthEntry>>(emptyList())
    val healthAdminMemberEntries: StateFlow<List<HealthEntry>> = _healthAdminMemberEntries.asStateFlow()
    private val _healthAdminMemberProfile = MutableStateFlow<HealthProfile?>(null)
    val healthAdminMemberProfile: StateFlow<HealthProfile?> = _healthAdminMemberProfile.asStateFlow()

    // Winner Management State
    private val _thisMonthWinner = MutableStateFlow<WinnerModel?>(null)
    val thisMonthWinner: StateFlow<WinnerModel?> = _thisMonthWinner.asStateFlow()

    private val _allWinners = MutableStateFlow<List<WinnerModel>>(emptyList())
    val allWinners: StateFlow<List<WinnerModel>> = _allWinners.asStateFlow()

    private val _schemes = MutableStateFlow<List<SchemeModel>>(emptyList())
    val schemes: StateFlow<List<SchemeModel>> = _schemes.asStateFlow()

    private val _tradingTrades = MutableStateFlow<List<TradingTradeModel>>(emptyList())
    val tradingTrades: StateFlow<List<TradingTradeModel>> = _tradingTrades.asStateFlow()

    private val _tradingCommissions = MutableStateFlow<List<TradingCommissionModel>>(emptyList())
    val tradingCommissions: StateFlow<List<TradingCommissionModel>> = _tradingCommissions.asStateFlow()

    private val _memberDownlineMembers = MutableStateFlow<List<MemberEntity>>(emptyList())
    val memberDownlineMembers: StateFlow<List<MemberEntity>> = _memberDownlineMembers.asStateFlow()
    
    private val _schemeCommissions = MutableStateFlow<List<SchemeCommissionModel>>(emptyList())
    val schemeCommissions: StateFlow<List<SchemeCommissionModel>> = _schemeCommissions.asStateFlow()

    // Announcement Management State
    private val _announcements = MutableStateFlow<List<AnnouncementModel>>(emptyList())
    val announcements: StateFlow<List<AnnouncementModel>> = _announcements.asStateFlow()

    private val _activeAnnouncement = MutableStateFlow<AnnouncementModel?>(null)
    val activeAnnouncement: StateFlow<AnnouncementModel?> = _activeAnnouncement.asStateFlow()

    private val _showLoginAnnouncementDialog = MutableStateFlow(false)
    val showLoginAnnouncementDialog: StateFlow<Boolean> = _showLoginAnnouncementDialog.asStateFlow()

    // Admin Credentials State
    private val _adminUsername = MutableStateFlow("")
    val adminUsername: StateFlow<String> = _adminUsername.asStateFlow()

    private val _adminPassword = MutableStateFlow("")
    val adminPassword: StateFlow<String> = _adminPassword.asStateFlow()

    init {
        loadSavedAdminCredentials()
        val appearancePrefs = application.getSharedPreferences("quantum_appearance", android.content.Context.MODE_PRIVATE)
        _appTheme.value = appearancePrefs.getString("color_palette", "Navy") ?: "Navy"
        _appDesign.value = "Premium Corporate"
        appearancePrefs.edit().putString("design_style", "Premium Corporate").apply()
        _isDarkMode.value = appearancePrefs.getBoolean("dark_mode", false)
        loadSavedWinner()
        loadSavedAnnouncements()
        viewModelScope.launch {
            // Keep the customer APK pointed at the current Google Apps Script deployment.
            // Preserve any non-empty custom URL, but replace the previous retired deployments.
            val configured = repository.googleSheetConfig.firstOrNull()
            val currentUrl = configured?.webAppUrl.orEmpty()
            val isRetiredDeployment =
                currentUrl.contains("AKfycbyq9r5DRSRjwxT4bL5eauRRDYr3hj1dY_7GbJFSpkw2DE8FhLFioRpWECOxLGgJT_fFqA") ||
                currentUrl.contains("AKfycbxoGneNATpyVyjjYL44Ot1O_5GjnmorrHt39tV5L1hR-9ZTLbZJsosUHzMc0WtUhPKXsA")
            if (currentUrl.isBlank() || isRetiredDeployment) {
                repository.saveGoogleSheetConfig(
                    (configured ?: GoogleSheetConfigEntity()).copy(
                        webAppUrl = "https://script.google.com/macros/s/AKfycbxEwiuWOgHT9ANcr9kPyR-TXub_WylA8kQiEnFB9aA5ZDIYU07zUS1thpYq11qSPOOZrQ/exec",
                        autoSyncEnabled = true
                    )
                )
            }
            restoreAdminSession()
        }
    }

    private suspend fun restoreAdminSession() {
        val prefs = getApplication<Application>().getSharedPreferences("admin_prefs", android.content.Context.MODE_PRIVATE)
        val token = prefs.getString("admin_session_token", "").orEmpty()
        if (token.isBlank()) return
        val config = repository.googleSheetConfig.firstOrNull()
        val url = config?.webAppUrl.orEmpty()
        if (url.isBlank()) return
        val result = withTimeoutOrNull(15000L) { syncManager.fetchDataFromSheet(url, token) }
        val json = result?.getOrNull()
        if (json == null) {
            prefs.edit().remove("admin_session_token").apply()
            return
        }
        _adminUsername.value = prefs.getString("admin_username", "admin") ?: "admin"
        _currentUser.value = MemberEntity(
            memberId = "ADMIN001", name = _adminUsername.value, mobile = "",
            joiningDate = "", passwordPin = "", isAdmin = true, status = "Active"
        )
        _isAdminLoggedIn.value = true
        runCatching { parseAndApplySheetData(json) }
    }

    private fun loadSavedAdminCredentials() {
        try {
            val prefs = getApplication<Application>().getSharedPreferences("admin_prefs", android.content.Context.MODE_PRIVATE)
            val savedUser = prefs.getString("admin_username", "") ?: ""
            _adminUsername.value = savedUser
            _adminPassword.value = ""
        } catch (e: Exception) {
            Log.e("QuantumViewModel", "Error loading admin credentials", e)
        }
    }

    private fun loadSavedWinner() {
        // Winners are loaded from the authenticated Google Sheet after admin sign-in.
        _thisMonthWinner.value = null
        _allWinners.value = emptyList()
    }

    private fun persistWinners(winners: List<WinnerModel>, activeWinner: WinnerModel?) {
        // In-memory display cache only. The Google Sheet is the canonical winner ledger.
        _thisMonthWinner.value = activeWinner ?: winners.firstOrNull()
        _allWinners.value = winners
    }

    fun declareWinner(
        memberId: String,
        name: String,
        monthName: String,
        prizeAmount: String,
        remarks: String = "Committee Lucky Draw Winner"
    ) {
        viewModelScope.launch {
            val today = java.text.SimpleDateFormat("dd-MM-yyyy", java.util.Locale.getDefault()).format(java.util.Date())
            val winner = WinnerModel(
                memberId = memberId.trim(), name = name.trim(), monthName = monthName.trim(),
                prizeAmount = prizeAmount.trim(), dateAnnounced = today, remarks = remarks.trim()
            )
            val result = saveWinnerToSheet(winner, true)
            if (result.isFailure) {
                _syncMessage.value = result.exceptionOrNull()?.message ?: "Winner could not be saved to Google Sheet."
                return@launch
            }
            val updated = listOf(winner) + _allWinners.value.filterNot { it.monthName.equals(winner.monthName, true) }
            persistWinners(updated, winner)
            addAuditLog("Declared Winner " + winner.name + " (" + winner.memberId + ") for " + winner.monthName, "Winners")
            _syncMessage.value = "Winner saved to Google Sheet."
        }
    }

    private suspend fun saveWinnerToSheet(winner: WinnerModel, setActive: Boolean, originalMonthName: String = ""): Result<String> {
        val prefs = getApplication<Application>().getSharedPreferences("admin_prefs", android.content.Context.MODE_PRIVATE)
        val token = prefs.getString("admin_session_token", "").orEmpty()
        val url = repository.googleSheetConfig.firstOrNull()?.webAppUrl.orEmpty()
        return syncManager.saveWinnerRecord(url, token, winner, setActive, originalMonthName)
    }

    fun saveTradingTrade(
        clientId: String,
        clientName: String,
        memberId: String,
        referralMemberId: String,
        grossProfit: Double,
        tradingCharges: Double,
        tradeDate: String,
        remarks: String,
        onResult: (Boolean, String) -> Unit = { _, _ -> }
    ) {
        viewModelScope.launch {
            val prefs = getApplication<Application>().getSharedPreferences("admin_prefs", android.content.Context.MODE_PRIVATE)
            val token = prefs.getString("admin_session_token", "").orEmpty()
            val url = repository.googleSheetConfig.firstOrNull()?.webAppUrl.orEmpty()
            val trade = org.json.JSONObject().apply {
                put("clientId", clientId.trim())
                put("clientName", clientName.trim())
                put("memberId", memberId.trim())
                put("referralMemberId", referralMemberId.trim())
                put("grossProfit", grossProfit)
                put("tradingCharges", tradingCharges)
                put("tradeDate", tradeDate.trim())
                put("remarks", remarks.trim())
            }
            val result = syncManager.saveTradingTrade(url, token, trade)
            if (result.isSuccess) {
                val savedMessage = result.getOrNull() ?: "Trading record saved to Google Sheet."
                _syncMessage.value = savedMessage
                // Confirm the write immediately; a later refresh failure must not report a saved trade as failed.
                onResult(true, savedMessage)
                syncFromGoogleSheet()
            } else {
                val message = result.exceptionOrNull()?.message ?: "Trading record could not be saved."
                _syncMessage.value = message
                onResult(false, message)
            }
        }
    }

    fun payTradingCommission(commissionId: String, amount: Double, paymentMethod: String, transactionNumber: String, paidDate: String, onResult: (Boolean, String) -> Unit = { _, _ -> }) {
        viewModelScope.launch {
            val prefs = getApplication<Application>().getSharedPreferences("admin_prefs", android.content.Context.MODE_PRIVATE)
            val token = prefs.getString("admin_session_token", "").orEmpty()
            val url = repository.googleSheetConfig.firstOrNull()?.webAppUrl.orEmpty()
            val payment = org.json.JSONObject().apply {
                put("commissionId", commissionId)
                put("amount", amount)
                put("paymentMethod", paymentMethod.trim())
                put("transactionNumber", transactionNumber.trim())
                put("paidDate", paidDate.trim())
            }
            val result = syncManager.payTradingCommission(url, token, payment)
            if (result.isFailure) {
                val message = result.exceptionOrNull()?.message ?: "Trading commission payout failed."
                _syncMessage.value = message
                onResult(false, message)
            } else {
                val savedMessage = result.getOrNull() ?: "Trading commission payout saved to Google Sheet."
                _syncMessage.value = savedMessage
                onResult(true, savedMessage)
                syncFromGoogleSheet()
            }
        }
    }

    fun recordSchemeCommission(memberId: String, amount: Double, date: String, remarks: String, onResult: (Boolean, String) -> Unit = { _, _ -> }) {
        submitSchemeCommission("RECORD", memberId, amount, date, "", "", remarks, onResult)
    }

    fun paySchemeCommission(memberId: String, amount: Double, date: String, method: String, transactionNumber: String, remarks: String, onResult: (Boolean, String) -> Unit = { _, _ -> }) {
        submitSchemeCommission("PAY", memberId, amount, date, method, transactionNumber, remarks, onResult)
    }

    private fun submitSchemeCommission(type: String, memberId: String, amount: Double, date: String, method: String, transactionNumber: String, remarks: String, onResult: (Boolean, String) -> Unit) {
        viewModelScope.launch {
            val prefs = getApplication<Application>().getSharedPreferences("admin_prefs", android.content.Context.MODE_PRIVATE)
            val token = prefs.getString("admin_session_token", "").orEmpty()
            val url = repository.googleSheetConfig.firstOrNull()?.webAppUrl.orEmpty()
            val entry = org.json.JSONObject().apply {
                put("memberId", memberId.trim())
                put("amount", amount)
                put("date", date.trim())
                put("paymentMethod", method.trim())
                put("transactionNumber", transactionNumber.trim())
                put("remarks", remarks.trim())
            }
            val result = if (type == "RECORD") syncManager.recordSchemeCommission(url, token, entry)
                else syncManager.paySchemeCommission(url, token, entry)
            if (result.isFailure) {
                val message = result.exceptionOrNull()?.message ?: "Scheme commission could not be saved."
                _syncMessage.value = message
                onResult(false, message)
            } else {
                syncFromGoogleSheet { ok, message -> onResult(ok, message) }
            }
        }
    }

    fun saveScheme(scheme: SchemeModel, onResult: (Boolean, String) -> Unit = { _, _ -> }) {
        viewModelScope.launch {
            val prefs = getApplication<Application>().getSharedPreferences("admin_prefs", android.content.Context.MODE_PRIVATE)
            val token = prefs.getString("admin_session_token", "").orEmpty()
            val url = repository.googleSheetConfig.firstOrNull()?.webAppUrl.orEmpty()
            val payload = org.json.JSONObject().apply {
                put("schemeId", scheme.schemeId)
                put("name", scheme.name.trim())
                put("monthlyAmount", scheme.monthlyAmount)
                put("durationMonths", scheme.durationMonths)
                put("expectedReturn", scheme.expectedReturn)
                put("description", scheme.description.trim())
                put("status", scheme.status)
            }
            val result = syncManager.saveSchemeRecord(url, token, payload)
            if (result.isSuccess) {
                syncFromGoogleSheet { ok, message -> onResult(ok, message) }
            } else {
                val message = result.exceptionOrNull()?.message ?: "Scheme save failed."
                _syncMessage.value = message
                onResult(false, message)
            }
        }
    }

    fun updateWinnerEntry(
        originalMonthName: String,
        updatedWinner: WinnerModel,
        setAsActive: Boolean = false
    ) {
        viewModelScope.launch {
            val makeActive = setAsActive || _thisMonthWinner.value?.monthName.equals(originalMonthName, ignoreCase = true)
            val result = saveWinnerToSheet(updatedWinner, makeActive, originalMonthName)
            if (result.isFailure) {
                _syncMessage.value = result.exceptionOrNull()?.message ?: "Winner update failed."
                return@launch
            }
            val current = _allWinners.value.filterNot {
                it.monthName.equals(originalMonthName, true) || it.monthName.equals(updatedWinner.monthName, true)
            }
            val updated = listOf(updatedWinner) + current
            val active = if (makeActive) updatedWinner else _thisMonthWinner.value
            persistWinners(updated, active)
            addAuditLog("Updated Winner Entry " + updatedWinner.name + " for " + updatedWinner.monthName, "Winners")
            _syncMessage.value = "Winner updated in Google Sheet."
        }
    }

    fun deleteWinnerEntry(monthName: String) {
        viewModelScope.launch {
            val prefs = getApplication<Application>().getSharedPreferences("admin_prefs", android.content.Context.MODE_PRIVATE)
            val token = prefs.getString("admin_session_token", "").orEmpty()
            val url = repository.googleSheetConfig.firstOrNull()?.webAppUrl.orEmpty()
            val server = syncManager.deleteSheetRecord(url, token, "WINNER", monthName)
            if (server.isFailure) {
                _syncMessage.value = server.exceptionOrNull()?.message ?: "Winner deletion failed."
                return@launch
            }
            val currentList = _allWinners.value.filterNot { it.monthName.equals(monthName, ignoreCase = true) }
            val newActive = if (_thisMonthWinner.value?.monthName.equals(monthName, ignoreCase = true)) currentList.firstOrNull() else _thisMonthWinner.value
            persistWinners(currentList, newActive)
            addAuditLog("Deleted Winner Entry for $monthName", "Winners")
        }
    }

    fun setActiveWinner(winner: WinnerModel) {
        viewModelScope.launch {
            val result = saveWinnerToSheet(winner, true)
            if (result.isFailure) {
                _syncMessage.value = result.exceptionOrNull()?.message ?: "Could not set active winner."
                return@launch
            }
            persistWinners(_allWinners.value, winner)
            addAuditLog("Set Active Winner to " + winner.name + " (" + winner.monthName + ")", "Winners")
            _syncMessage.value = "Active winner updated in Google Sheet."
        }
    }

    private fun loadSavedAnnouncements() {
        try {
            val prefs = getApplication<Application>().getSharedPreferences("announcement_prefs", android.content.Context.MODE_PRIVATE)
            val jsonStr = prefs.getString("all_announcements_json", null)
            val list = mutableListOf<AnnouncementModel>()

            if (!jsonStr.isNullOrBlank()) {
                val arr = org.json.JSONArray(jsonStr)
                for (i in 0 until arr.length()) {
                    val obj = arr.getJSONObject(i)
                    list.add(
                        AnnouncementModel(
                            id = obj.optString("id", java.util.UUID.randomUUID().toString()),
                            title = obj.optString("title"),
                            message = obj.optString("message"),
                            datePosted = obj.optString("datePosted"),
                            category = obj.optString("category", "Notice"),
                            isActive = obj.optBoolean("isActive", true),
                            mustAcknowledgeOnLogin = obj.optBoolean("mustAcknowledgeOnLogin", true),
                            author = obj.optString("author", "Qurratulain Committee")
                        )
                    )
                }
            }

            val active = list.firstOrNull { it.isActive }
            _announcements.value = list
            _activeAnnouncement.value = active
        } catch (e: Exception) {
            Log.e("QuantumViewModel", "Error loading announcements", e)
        }
    }

    private fun persistAnnouncements(list: List<AnnouncementModel>, active: AnnouncementModel?) {
        try {
            val prefs = getApplication<Application>().getSharedPreferences("announcement_prefs", android.content.Context.MODE_PRIVATE)
            val editor = prefs.edit()
            val arr = org.json.JSONArray()
            list.forEach { ann ->
                val obj = org.json.JSONObject()
                obj.put("id", ann.id)
                obj.put("title", ann.title)
                obj.put("message", ann.message)
                obj.put("datePosted", ann.datePosted)
                obj.put("category", ann.category)
                obj.put("isActive", ann.isActive)
                obj.put("mustAcknowledgeOnLogin", ann.mustAcknowledgeOnLogin)
                obj.put("author", ann.author)
                arr.put(obj)
            }
            editor.putString("all_announcements_json", arr.toString())
            editor.apply()

            _announcements.value = list
            _activeAnnouncement.value = active ?: list.firstOrNull { it.isActive }
        } catch (e: Exception) {
            Log.e("QuantumViewModel", "Error persisting announcements", e)
        }
    }

    fun saveNewAnnouncement(
        title: String,
        message: String,
        category: String = "Notice",
        mustAcknowledgeOnLogin: Boolean = true,
        author: String = "Qurratulain Committee"
    ) {
        val today = java.text.SimpleDateFormat("dd-MM-yyyy", java.util.Locale.getDefault()).format(java.util.Date())
        val newAnn = AnnouncementModel(
            id = "ANN_${System.currentTimeMillis() % 100000}",
            title = title.trim(),
            message = message.trim(),
            datePosted = today,
            category = category.trim(),
            isActive = true,
            mustAcknowledgeOnLogin = mustAcknowledgeOnLogin,
            author = author.trim()
        )
        val updated = listOf(newAnn) + _announcements.value
        persistAnnouncements(updated, newAnn)
        addAuditLog("Created Announcement: ${newAnn.title}", "Announcements")
        triggerGoogleSheetsSync()
    }

    fun updateAnnouncement(ann: AnnouncementModel) {
        val currentList = _announcements.value.toMutableList()
        val index = currentList.indexOfFirst { it.id == ann.id }
        if (index >= 0) {
            currentList[index] = ann
        } else {
            currentList.add(0, ann)
        }
        val active = if (ann.isActive) ann else currentList.firstOrNull { it.isActive }
        persistAnnouncements(currentList, active)
        addAuditLog("Updated Announcement: ${ann.title}", "Announcements")
        triggerGoogleSheetsSync()
    }

    fun deleteAnnouncement(id: String) {
        viewModelScope.launch {
            val prefs = getApplication<Application>().getSharedPreferences("admin_prefs", android.content.Context.MODE_PRIVATE)
            val token = prefs.getString("admin_session_token", "").orEmpty()
            val url = repository.googleSheetConfig.firstOrNull()?.webAppUrl.orEmpty()
            val server = syncManager.deleteSheetRecord(url, token, "ANNOUNCEMENT", id)
            if (server.isFailure) {
                _syncMessage.value = server.exceptionOrNull()?.message ?: "Announcement deletion failed."
                return@launch
            }
            val updated = _announcements.value.filterNot { it.id == id }
            val newActive = updated.firstOrNull { it.isActive }
            persistAnnouncements(updated, newActive)
            addAuditLog("Deleted Announcement ID: $id", "Announcements")
        }
    }

    fun setActiveAnnouncement(ann: AnnouncementModel) {
        val updated = _announcements.value.map {
            it.copy(isActive = it.id == ann.id)
        }
        persistAnnouncements(updated, ann.copy(isActive = true))
        addAuditLog("Set Active Announcement: ${ann.title}", "Announcements")
        triggerGoogleSheetsSync()
    }

    fun dismissLoginAnnouncement() {
        _showLoginAnnouncementDialog.value = false
    }

    fun showLoginAnnouncement() {
        if (_activeAnnouncement.value != null) {
            _showLoginAnnouncementDialog.value = true
        }
    }

    fun setAppTheme(theme: String) {
        _appTheme.value = theme
        getApplication<Application>().getSharedPreferences("quantum_appearance", android.content.Context.MODE_PRIVATE).edit().putString("color_palette", theme).apply()
    }

    fun setAppDesign(design: String) {
        _appDesign.value = "Premium Corporate"
        getApplication<Application>().getSharedPreferences("quantum_appearance", android.content.Context.MODE_PRIVATE).edit().putString("design_style", "Premium Corporate").apply()
    }

    fun toggleDarkMode() {
        val enabled = !_isDarkMode.value
        _isDarkMode.value = enabled
        getApplication<Application>().getSharedPreferences("quantum_appearance", android.content.Context.MODE_PRIVATE).edit().putBoolean("dark_mode", enabled).apply()
    }

    // Data Flows
    val allMembers: StateFlow<List<MemberEntity>> = repository.allMembers.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val allAssets: StateFlow<List<com.example.data.db.AssetEntity>> = repository.allAssets.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val allSipTransactions: StateFlow<List<com.example.data.db.SipTransactionEntity>> = repository.allSipTransactions.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val allRepayments: StateFlow<List<RepaymentEntity>> = repository.allRepayments
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val allAuditLogs: StateFlow<List<AuditLogEntity>> = repository.allAuditLogs
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val totalMembersCount: StateFlow<Int> = repository.totalMembersCount
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)

    // Admin Filters & Search
    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _statusFilter = MutableStateFlow("All") // All, Active, Completed, Pending
    val statusFilter: StateFlow<String> = _statusFilter.asStateFlow()

    val filteredMembers: StateFlow<List<MemberEntity>> = combine(
        allMembers,
        _searchQuery,
        _statusFilter
    ) { members, query, filter ->
        members.filter { m ->
            if (m.isAdmin) return@filter false
            val matchesQuery = query.isBlank() ||
                    m.name.contains(query, ignoreCase = true) ||
                    m.memberId.contains(query, ignoreCase = true) ||
                    m.mobile.contains(query, ignoreCase = true) ||
                    (m.sponsorId?.contains(query, ignoreCase = true) ?: false)

            val matchesFilter = when (filter) {
                "Active" -> m.status == "Active"
                "Completed" -> m.status == "Completed"
                "Inactive" -> m.status == "Inactive"
                else -> true
            }

            matchesQuery && matchesFilter
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // Currently Selected User Plans
    private val _selectedPlanId = MutableStateFlow<Long?>(null)
    val selectedPlanId: StateFlow<Long?> = _selectedPlanId.asStateFlow()

    val currentUserPlans: StateFlow<List<PlanEntity>> = _currentUser.flatMapLatest { user ->
        if (user != null) repository.getPlansForMember(user.memberId) else flowOf(emptyList())
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val currentUserActivePlan: StateFlow<PlanEntity?> = combine(currentUserPlans, _selectedPlanId) { plans, selectedId ->
        if (selectedId != null) {
            plans.find { it.planId == selectedId } ?: plans.firstOrNull()
        } else {
            plans.firstOrNull()
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    val currentPlanInstallments: StateFlow<List<InstallmentEntity>> = currentUserActivePlan.flatMapLatest { plan ->
        if (plan != null) repository.getInstallmentsForPlan(plan.planId) else flowOf(emptyList())
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val userTeamMembers: StateFlow<List<MemberEntity>> = _currentUser.flatMapLatest { user ->
        if (user != null) repository.getDirectDownlines(user.memberId) else flowOf(emptyList())
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // All Plans & Installments for Admin
    val allPlans: StateFlow<List<PlanEntity>> = repository.allPlans
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val allInstallments: StateFlow<List<InstallmentEntity>> = repository.allInstallments
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // Admin Selected Member View
    private val _adminSelectedMemberId = MutableStateFlow<String?>(null)
    val adminSelectedMemberId: StateFlow<String?> = _adminSelectedMemberId.asStateFlow()

    val adminSelectedMember: StateFlow<MemberEntity?> = _adminSelectedMemberId.flatMapLatest { id ->
        if (id != null) repository.getMember(id) else flowOf(null)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    val adminSelectedMemberPlans: StateFlow<List<PlanEntity>> = _adminSelectedMemberId.flatMapLatest { id ->
        if (id != null) repository.getPlansForMember(id) else flowOf(emptyList())
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // Sync State
    val googleSheetConfig: StateFlow<GoogleSheetConfigEntity?> = repository.googleSheetConfig
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    private val _isSyncing = MutableStateFlow(false)
    val isSyncing: StateFlow<Boolean> = _isSyncing.asStateFlow()

    private val _syncMessage = MutableStateFlow<String?>(null)
    val syncMessage: StateFlow<String?> = _syncMessage.asStateFlow()

    private val _pendingRegistrations = MutableStateFlow<List<RegistrationRequestModel>>(emptyList())
    val pendingRegistrations: StateFlow<List<RegistrationRequestModel>> = _pendingRegistrations.asStateFlow()

    val firebaseAuthManager = com.example.data.auth.FirebaseAuthManager()

    // Auth Functions
    fun loginUser(memberIdInput: String, passwordPinInput: String) {
        viewModelScope.launch {
            val identifier = memberIdInput.trim()
            val pin = passwordPinInput.trim()
            if (identifier.isBlank() || pin.isBlank()) {
                _loginError.value = if (_language.value == "hi") "कृपया सदस्य ID और PIN भरें।" else "Please enter Member ID and PIN."
                return@launch
            }

            _loginError.value = null
            // Remove legacy PIN copies from Room before any authenticated record is cached.
            repository.clearAllCachedMemberPins()
            val url = repository.googleSheetConfig.firstOrNull()?.webAppUrl.orEmpty()
            if (url.isBlank()) {
                _loginError.value = if (_language.value == "hi") "Google Sheet लॉगिन सेवा कॉन्फ़िगर नहीं है।" else "Google Sheets login service is not configured."
                return@launch
            }

            _isSyncing.value = true
            val authResult = withTimeoutOrNull(20000L) {
                syncManager.authenticateMember(url, identifier, pin)
            }
            _isSyncing.value = false

            if (authResult == null) {
                _loginError.value = if (_language.value == "hi") "लॉगिन सेवा का समय समाप्त हो गया।" else "Login request timed out."
                return@launch
            }
            if (authResult.isFailure) {
                _loginError.value = authResult.exceptionOrNull()?.message ?: "Login failed."
                return@launch
            }

            val response = authResult.getOrNull() ?: run {
                _loginError.value = "Empty login response."
                return@launch
            }
            try {
                parseAndApplySheetData(response)
                val memberId = response.optJSONArray("members")?.optJSONObject(0)?.optString("memberId").orEmpty()
                if (memberId.isBlank()) {
                    _loginError.value = "Authenticated member ID was missing."
                    return@launch
                }
                // Accept the canonical response field plus compatibility aliases used by
                // earlier Apps Script deployments. Never continue without a server-issued token.
                val memberToken = sequenceOf(
                    response.optString("memberSessionToken"),
                    response.optString("member_session_token"),
                    response.optString("memberToken"),
                    response.optString("sessionToken")
                ).firstOrNull { it.isNotBlank() && it != "null" }.orEmpty()
                if (memberToken.isBlank()) {
                    throw IllegalStateException(
                        "Google Sheet login succeeded but returned no member session token. " +
                            "The Apps Script deployment connected to this app is outdated."
                    )
                }
                getApplication<Application>().getSharedPreferences("member_prefs", android.content.Context.MODE_PRIVATE)
                    .edit().putString("member_session_token", memberToken).putString("member_id", memberId).apply()
                repository.retainOnlyMemberData(memberId)
                val authenticatedMember = repository.getMemberDirect(memberId)
                if (authenticatedMember == null || memberId.isBlank()) {
                    _loginError.value = "Authenticated member record could not be loaded."
                    return@launch
                }
                _currentUser.value = authenticatedMember.copy(passwordPin = "")
                _isAdminLoggedIn.value = false
                _loginError.value = null
                if (_activeAnnouncement.value?.isActive == true && _activeAnnouncement.value?.mustAcknowledgeOnLogin == true) {
                    _showLoginAnnouncementDialog.value = true
                }
            } catch (e: Exception) {
                Log.e("QuantumViewModel", "Unable to apply authenticated member data", e)
                _loginError.value = e.localizedMessage ?: "Unable to load member account."
            }
        }
    }

    fun loginWithGoogleCredentialManager(context: android.content.Context) {
        _loginError.value = if (_language.value == "hi")
            "सुरक्षित सदस्य लॉगिन के लिए Member ID और Sheet PIN का उपयोग करें।"
        else
            "Use Member ID and the PIN verified against Google Sheets for secure member login."
    }

    fun loginWithFirebaseEmail(emailInput: String, passwordInput: String, isSignUp: Boolean = false) {
        _loginError.value = if (_language.value == "hi")
            "सुरक्षित सदस्य लॉगिन के लिए Member ID और Sheet PIN का उपयोग करें।"
        else
            "Email sign-in is disabled until it is linked to a verified Google Sheets member account."
    }

    fun submitRegistration(name: String, mobile: String, invitationToken: String, onResult: (Boolean, String) -> Unit) {
        viewModelScope.launch {
            val url = repository.googleSheetConfig.firstOrNull()?.webAppUrl.orEmpty()
            if (url.isBlank()) {
                onResult(false, "Google Sheets registration service is not configured.")
                return@launch
            }
            _isSyncing.value = true
            val result = withTimeoutOrNull(20000L) {
                syncManager.submitRegistration(url, name, mobile, invitationToken)
            }
            _isSyncing.value = false
            if (result == null) {
                onResult(false, "Registration request timed out. Please try again.")
                return@launch
            }
            if (result.isFailure) {
                onResult(false, result.exceptionOrNull()?.message ?: "Registration failed.")
                return@launch
            }
            val response = result.getOrNull()
            val requestId = response?.optString("requestId").orEmpty()
            val warning = if (response?.optBoolean("duplicateNameWarning") == true) " Similar name already exists; Main Admin will verify it." else ""
            onResult(true, "Request submitted. Registration is Pending Main Admin approval. Reference: $requestId.$warning")
        }
    }

    fun loadPendingRegistrations(onResult: ((Boolean, String) -> Unit)? = null) {
        viewModelScope.launch {
            val prefs = getApplication<Application>().getSharedPreferences("admin_prefs", android.content.Context.MODE_PRIVATE)
            val token = prefs.getString("admin_session_token", "").orEmpty()
            val url = repository.googleSheetConfig.firstOrNull()?.webAppUrl.orEmpty()
            val result = syncManager.registrationAdminJsonAction(url, token, "GET_PENDING_REGISTRATIONS")
            if (result.isFailure) {
                onResult?.invoke(false, result.exceptionOrNull()?.message ?: "Could not load registrations.")
                return@launch
            }
            val array = result.getOrNull()?.optJSONArray("registrations") ?: org.json.JSONArray()
            _pendingRegistrations.value = (0 until array.length()).mapNotNull { i ->
                val item = array.optJSONObject(i) ?: return@mapNotNull null
                RegistrationRequestModel(item.optString("requestId"), item.optString("name"), item.optString("mobile"), item.optString("submittedAt"), item.optString("status"))
            }
            onResult?.invoke(true, "Pending registrations refreshed.")
        }
    }

    fun createRegistrationInvite(onResult: (Boolean, String) -> Unit) {
        viewModelScope.launch {
            val prefs = getApplication<Application>().getSharedPreferences("admin_prefs", android.content.Context.MODE_PRIVATE)
            val token = prefs.getString("admin_session_token", "").orEmpty()
            val url = repository.googleSheetConfig.firstOrNull()?.webAppUrl.orEmpty()
            val result = syncManager.registrationAdminJsonAction(url, token, "CREATE_REGISTRATION_INVITE")
            if (result.isFailure) {
                onResult(false, result.exceptionOrNull()?.message ?: "Could not create invitation.")
                return@launch
            }
            val json = result.getOrNull()
            onResult(true, json?.optString("invitationLink").orEmpty())
        }
    }

    fun approveRegistration(requestId: String, onResult: (Boolean, String) -> Unit) {
        viewModelScope.launch {
            val prefs = getApplication<Application>().getSharedPreferences("admin_prefs", android.content.Context.MODE_PRIVATE)
            val token = prefs.getString("admin_session_token", "").orEmpty()
            val url = repository.googleSheetConfig.firstOrNull()?.webAppUrl.orEmpty()
            val result = syncManager.registrationAdminJsonAction(url, token, "APPROVE_REGISTRATION", org.json.JSONObject().put("requestId", requestId))
            if (result.isFailure) {
                onResult(false, result.exceptionOrNull()?.message ?: "Approval failed.")
                return@launch
            }
            val json = result.getOrNull()
            onResult(true, "Member ID: ${json?.optString("memberId")} | Initial PIN: ${json?.optString("initialPin")}")
            loadPendingRegistrations()
            syncFromGoogleSheet()
        }
    }

    fun rejectRegistration(requestId: String, reason: String = "Please correct the details and apply again.", onResult: (Boolean, String) -> Unit) {
        viewModelScope.launch {
            val prefs = getApplication<Application>().getSharedPreferences("admin_prefs", android.content.Context.MODE_PRIVATE)
            val token = prefs.getString("admin_session_token", "").orEmpty()
            val url = repository.googleSheetConfig.firstOrNull()?.webAppUrl.orEmpty()
            val fields = org.json.JSONObject().put("requestId", requestId).put("reason", reason)
            val result = syncManager.registrationAdminJsonAction(url, token, "REJECT_REGISTRATION", fields)
            if (result.isFailure) {
                onResult(false, result.exceptionOrNull()?.message ?: "Rejection failed.")
                return@launch
            }
            onResult(true, result.getOrNull()?.optString("message") ?: "Registration rejected.")
            loadPendingRegistrations()
        }
    }

    fun loginAdmin(usernameInput: String, passwordInput: String) {
        viewModelScope.launch {
            val user = usernameInput.trim()
            val pass = passwordInput
            if (user.isBlank() || pass.isBlank()) {
                _loginError.value = if (_language.value == "hi") "कृपया एडमिन यूजरनेम और पासवर्ड दर्ज करें" else "Please enter Admin Username and Password."
                return@launch
            }
            val url = repository.googleSheetConfig.firstOrNull()?.webAppUrl.orEmpty()
            if (url.isBlank()) {
                _loginError.value = "Google Sheets Web App URL is not configured."
                return@launch
            }
            _loginError.value = null
            _isSyncing.value = true
            val result = withTimeoutOrNull(20000L) { syncManager.authenticateAdmin(url, user, pass) }
            _isSyncing.value = false
            if (result == null) {
                _loginError.value = "Admin login request timed out."
                return@launch
            }
            if (result.isFailure) {
                _loginError.value = result.exceptionOrNull()?.message ?: "Invalid administrator credentials."
                return@launch
            }
            val response = result.getOrNull() ?: run {
                _loginError.value = "Empty admin login response."
                return@launch
            }
            val token = response.optString("sessionToken")
            if (token.isBlank()) {
                _loginError.value = "Admin server did not issue a session."
                return@launch
            }
            val prefs = getApplication<Application>().getSharedPreferences("admin_prefs", android.content.Context.MODE_PRIVATE)
            prefs.edit().putString("admin_username", response.optString("username", user))
                .putString("admin_session_token", token)
                .remove("admin_password").commit()
            _adminUsername.value = response.optString("username", user)
            _adminPassword.value = ""
            _currentUser.value = MemberEntity(
                memberId = "ADMIN001", name = _adminUsername.value, mobile = "",
                joiningDate = "", passwordPin = "", isAdmin = true, status = "Active"
            )
            _isAdminLoggedIn.value = true
            _loginError.value = null
            syncFromGoogleSheet()
        }
    }

    fun updateAdminCredentials(newUsername: String, newPasswordPin: String, onResult: (Boolean, String) -> Unit) {
        viewModelScope.launch {
            val user = newUsername.trim()
            val pass = newPasswordPin
            if (user.length < 3 || pass.length < 10) {
                onResult(false, "Admin username must be 3+ characters and password must be 10+ characters.")
                return@launch
            }
            val prefs = getApplication<Application>().getSharedPreferences("admin_prefs", android.content.Context.MODE_PRIVATE)
            val url = repository.googleSheetConfig.firstOrNull()?.webAppUrl.orEmpty()
            val token = prefs.getString("admin_session_token", "").orEmpty()
            val result = syncManager.updateAdminCredentials(url, token, user, pass)
            if (result.isFailure) {
                onResult(false, result.exceptionOrNull()?.message ?: "Failed to update admin credentials.")
                return@launch
            }
            prefs.edit().putString("admin_username", user).remove("admin_password").remove("admin_session_token").commit()
            _adminUsername.value = user
            _adminPassword.value = ""
            _isAdminLoggedIn.value = false
            _currentUser.value = null
            onResult(true, result.getOrNull() ?: "Admin credentials updated. Please sign in again.")
        }
    }

    fun updateMemberPaidCommission(memberId: String, paidAmount: Double) {
        viewModelScope.launch {
            repository.updateMemberPaidCommission(memberId, paidAmount)
        }
    }

    fun updateMemberPassword(
        memberId: String,
        currentPin: String,
        newPin: String,
        confirmPin: String,
        onResult: (Boolean, String) -> Unit
    ) {
        viewModelScope.launch {
            val curr = currentPin.trim()
            val newP = newPin.trim()
            val conf = confirmPin.trim()
            if (curr.isBlank() || newP.isBlank() || conf.isBlank()) {
                onResult(false, if (_language.value == "hi") "कृपया सभी फ़ील्ड भरें।" else "Please fill in all fields.")
                return@launch
            }
            if (newP != conf) {
                onResult(false, if (_language.value == "hi") "नया PIN और पुष्टि PIN मेल नहीं खाते।" else "New PIN and confirmation do not match.")
                return@launch
            }
            if (newP.length < 4) {
                onResult(false, if (_language.value == "hi") "नया PIN कम से कम 4 अक्षरों/अंकों का होना चाहिए।" else "New PIN must be at least 4 characters.")
                return@launch
            }
            val member = repository.getMemberDirect(memberId)
            if (member == null) {
                onResult(false, if (_language.value == "hi") "सदस्य नहीं मिला।" else "Member not found.")
                return@launch
            }
            val url = repository.googleSheetConfig.firstOrNull()?.webAppUrl.orEmpty()
            val result = syncManager.changeMemberPin(url, memberId, curr, newP)
            if (result.isFailure) {
                onResult(false, result.exceptionOrNull()?.message ?: "PIN update failed.")
                return@launch
            }
            repository.updateMember(member.copy(passwordPin = ""))
            if (_currentUser.value?.memberId == memberId) _currentUser.value = member.copy(passwordPin = "")
            onResult(true, result.getOrNull() ?: "PIN updated successfully.")
        }
    }

    fun updateMemberPhoto(
        memberId: String,
        photoUri: String?,
        onResult: (Boolean, String) -> Unit = { _, _ -> }
    ) {
        viewModelScope.launch {
            val member = repository.getMemberDirect(memberId)
            if (member == null) {
                onResult(false, if (_language.value == "hi") "सदस्य नहीं मिला।" else "Member not found.")
                return@launch
            }

            val app = getApplication<Application>()
            val url = repository.googleSheetConfig.firstOrNull()?.webAppUrl.orEmpty()
            if (url.isBlank()) {
                onResult(false, "Google Sheets Web App URL is not configured.")
                return@launch
            }

            val signedInUser = _currentUser.value
            try {
                if (signedInUser?.isAdmin == true) {
                    val adminToken = app.getSharedPreferences("admin_prefs", android.content.Context.MODE_PRIVATE)
                        .getString("admin_session_token", "").orEmpty()
                    if (adminToken.isBlank()) {
                        onResult(false, "Administrator sign-in required.")
                        return@launch
                    }
                    val updatedMember = member.copy(photoUri = photoUri)
                    repository.updateMember(updatedMember)
                    _isSyncing.value = true
                    val syncResult = syncManager.syncWithGoogleSheets(
                        url,
                        repository.getAllMembersDirect(),
                        repository.getAllPlansDirect(),
                        repository.getAllInstallmentsDirect(),
                        _allWinners.value,
                        _announcements.value,
                        repository.getAllAssetsDirect(),
                        repository.getAllSipTransactionsDirect(),
                        adminToken
                    )
                    _isSyncing.value = false
                    when (syncResult) {
                        is SyncResult.Success -> {
                            if (signedInUser.memberId == memberId) _currentUser.value = updatedMember
                        }
                        is SyncResult.Error -> {
                            repository.updateMember(member)
                            _syncMessage.value = syncResult.errorMessage
                            onResult(false, syncResult.errorMessage)
                            return@launch
                        }
                    }
                } else {
                    if (signedInUser?.memberId != memberId) {
                        onResult(false, "Members can update only their own profile photo.")
                        return@launch
                    }
                    val memberToken = app.getSharedPreferences("member_prefs", android.content.Context.MODE_PRIVATE)
                        .getString("member_session_token", "").orEmpty()
                    if (memberToken.isBlank()) {
                        onResult(false, "Member session expired. Please sign in again.")
                        return@launch
                    }
                    val result = syncManager.memberHealthAction(
                        url,
                        memberToken,
                        "UPDATE_MEMBER_PHOTO",
                        org.json.JSONObject().put("photoUri", photoUri.orEmpty())
                    )
                    if (result.isFailure) {
                        onResult(false, result.exceptionOrNull()?.message ?: "Profile photo could not be saved to Google Sheets.")
                        return@launch
                    }
                    val updatedMember = member.copy(photoUri = photoUri)
                    repository.updateMember(updatedMember)
                    _currentUser.value = updatedMember
                }

                val msg = if (photoUri != null) {
                    if (_language.value == "hi") "प्रोफ़ाइल फ़ोटो सभी डिवाइस के लिए Google Sheet में सेव हो गई।" else "Profile photo saved to Google Sheets for all devices."
                } else {
                    if (_language.value == "hi") "प्रोफ़ाइल फ़ोटो हटा दी गई।" else "Profile photo removed."
                }
                onResult(true, msg)
            } catch (e: Exception) {
                _isSyncing.value = false
                onResult(false, e.localizedMessage ?: "Failed to update photo.")
            }
        }
    }

    fun updateMemberProfile(
        memberId: String,
        newName: String,
        newMobile: String,
        newSponsorId: String?,
        newJoiningDate: String? = null,
        newStatus: String? = null,
        newPin: String? = null,
        newPhotoUri: String? = null,
        onResult: (Boolean, String) -> Unit = { _, _ -> }
    ) {
        viewModelScope.launch {
            val name = newName.trim()
            val mob = newMobile.trim()
            val spId = newSponsorId?.trim()?.ifBlank { null }
            val jDate = newJoiningDate?.trim()?.ifBlank { null }
            val status = newStatus?.trim()?.ifBlank { null }
            val pin = newPin?.trim()?.ifBlank { null }

            if (name.isBlank() || mob.isBlank()) {
                onResult(false, if (_language.value == "hi") "कृपया नाम और मोबाइल नंबर दर्ज करें।" else "Please enter Name and Mobile Number.")
                return@launch
            }

            val member = repository.getMemberDirect(memberId)
            if (member == null) {
                onResult(false, if (_language.value == "hi") "सदस्य नहीं मिला।" else "Member not found.")
                return@launch
            }

            try {
                val updatedMember = member.copy(
                    name = name,
                    mobile = mob,
                    sponsorId = spId,
                    joiningDate = jDate ?: member.joiningDate,
                    status = status ?: member.status,
                    passwordPin = pin ?: member.passwordPin,
                    photoUri = if (newPhotoUri != null) newPhotoUri.ifBlank { null } else member.photoUri
                )
                repository.updateMember(updatedMember)
                if (_currentUser.value?.memberId == memberId) {
                    _currentUser.value = updatedMember
                }
                addAuditLog("Member profile updated for ID: $memberId (Name: $name, Mobile: $mob, JoiningDate: ${updatedMember.joiningDate})", "Member Management")
                triggerGoogleSheetsSync()
                onResult(true, if (_language.value == "hi") "सदस्य प्रोफ़ाइल और जॉइनिंग डेट सफलतापूर्वक अपडेट हो गया!" else "Member profile & joining date updated successfully!")
            } catch (e: Exception) {
                onResult(false, e.localizedMessage ?: "Failed to update profile.")
            }
        }
    }

    fun deleteMember(memberId: String, onResult: (Boolean, String) -> Unit = { _, _ -> }) {
        viewModelScope.launch {
            try {
                val member = repository.getMemberDirect(memberId)
                if (member == null) {
                    onResult(false, if (_language.value == "hi") "सदस्य नहीं मिला।" else "Member not found.")
                    return@launch
                }
                val prefs = getApplication<Application>().getSharedPreferences("admin_prefs", android.content.Context.MODE_PRIVATE)
                val token = prefs.getString("admin_session_token", "").orEmpty()
                val url = repository.googleSheetConfig.firstOrNull()?.webAppUrl.orEmpty()
                val serverResult = syncManager.deleteMember(url, token, memberId)
                if (serverResult.isFailure) {
                    onResult(false, serverResult.exceptionOrNull()?.message ?: "Google Sheet deletion failed.")
                    return@launch
                }
                repository.deleteMember(memberId)
                if (_adminSelectedMemberId.value == memberId) _adminSelectedMemberId.value = null
                addAuditLog("Admin deleted Member: ${member.name} ($memberId) and associated sheet records", "Member Management")
                onResult(true, if (_language.value == "hi") "सदस्य और उसके संबंधित शीट रिकॉर्ड हटा दिए गए।" else "Member and associated Google Sheet records deleted.")
            } catch (e: Exception) {
                onResult(false, e.localizedMessage ?: "Failed to delete member.")
            }
        }
    }

    fun purgeDemoMembers(onResult: (Boolean, String) -> Unit = { _, _ -> }) {
        // Do not delete by hard-coded IDs: those IDs may belong to real members.
        onResult(false, if (_language.value == "hi")
            "डेमो रिकॉर्ड अब नहीं बनाए जाते। किसी वास्तविक सदस्य को हटाने के लिए सही सदस्य रिकॉर्ड चुनें।"
        else
            "Automatic demo records are disabled. No hard-coded member IDs will be deleted.")
    }

    fun getAppsScriptCode(): String = getApplication<Application>().assets.open("apps_script_code.txt").bufferedReader().use { it.readText() }

    fun deletePlan(planId: Long, onResult: (Boolean, String) -> Unit = { _, _ -> }) {
        viewModelScope.launch {
            try {
                val plan = repository.getPlanById(planId).firstOrNull()
                if (plan == null) {
                    onResult(false, "Plan not found.")
                    return@launch
                }
                val prefs = getApplication<Application>().getSharedPreferences("admin_prefs", android.content.Context.MODE_PRIVATE)
                val token = prefs.getString("admin_session_token", "").orEmpty()
                val url = repository.googleSheetConfig.firstOrNull()?.webAppUrl.orEmpty()
                val server = syncManager.deleteSheetRecord(url, token, "PLAN", planId.toString())
                if (server.isFailure) {
                    onResult(false, server.exceptionOrNull()?.message ?: "Google Sheet plan deletion failed.")
                    return@launch
                }
                repository.deletePlan(planId)
                addAuditLog("Admin deleted Plan #$planId for Member ${plan.memberId}", "Plan Management")
                onResult(true, "Plan #$planId and its payments were deleted from Google Sheet.")
            } catch (e: Exception) {
                onResult(false, e.localizedMessage ?: "Failed to delete plan.")
            }
        }
    }

    fun logout() {
        firebaseAuthManager.signOut()
        val prefs = getApplication<Application>().getSharedPreferences("admin_prefs", android.content.Context.MODE_PRIVATE)
        val token = prefs.getString("admin_session_token", "").orEmpty()
        prefs.edit().remove("admin_session_token").remove("admin_password").commit()
        getApplication<Application>().getSharedPreferences("member_prefs", android.content.Context.MODE_PRIVATE).edit().clear().apply()
        _healthEntries.value = emptyList()
        _healthProfile.value = HealthProfile()
        _currentUser.value = null
        _isAdminLoggedIn.value = false
        _memberDownlineMembers.value = emptyList()
        _adminSelectedMemberId.value = null
        _loginError.value = null
        if (token.isNotBlank()) {
            viewModelScope.launch {
                val url = repository.googleSheetConfig.firstOrNull()?.webAppUrl.orEmpty()
                if (url.isNotBlank()) runCatching { syncManager.logoutAdmin(url, token) }
            }
        }
    }

    fun toggleLanguage() {
        _language.value = if (_language.value == "en") "hi" else "en"
    }

    fun clearLoginError() {
        _loginError.value = null
    }

    // User Actions
    fun setSelectedPlan(planId: Long) {
        _selectedPlanId.value = planId
    }

    // Admin Actions
    fun setSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun setStatusFilter(filter: String) {
        _statusFilter.value = filter
    }

    fun selectMemberForAdmin(memberId: String?) {
        _adminSelectedMemberId.value = memberId
    }

    fun registerMember(
        name: String,
        mobile: String,
        sponsorId: String?,
        passwordPin: String,
        customMemberId: String?,
        onComplete: (Result<String>) -> Unit
    ) {
        viewModelScope.launch {
            try {
                val newId = repository.registerMember(name, mobile, sponsorId, passwordPin, customMemberId)
                val url = googleSheetConfig.value?.webAppUrl ?: ""
                if (url.isNotBlank()) {
                    _syncMessage.value = "✅ Member ($newId) registered! Syncing with Google Sheets..."
                    triggerGoogleSheetsSync()
                } else {
                    _syncMessage.value = "✅ Member ($newId) registered successfully!"
                }
                onComplete(Result.success(newId))
            } catch (e: Exception) {
                val errMsg = e.localizedMessage ?: "Failed to register member"
                _syncMessage.value = "❌ Registration Error: $errMsg"
                onComplete(Result.failure(e))
            }
        }
    }

    fun activateNewPlan(memberId: String, startDate: String, monthlyAmount: Double = 500.0, durationMonths: Int = 24, onComplete: () -> Unit) {
        viewModelScope.launch {
            repository.activateNewPlanForMember(memberId, startDate, monthlyAmount, durationMonths)
            // The ₹500 x 24-month plan pays referral commission once per plan activation,
            // never on monthly installments. Trading referrals remain a separate ledger.
            if (kotlin.math.abs(monthlyAmount - 500.0) < 0.001 && durationMonths == 24) {
                val joiningMember = repository.getMemberDirect(memberId)
                var sponsorId = joiningMember?.sponsorId.orEmpty().trim()
                val amounts = listOf(50.0, 30.0, 20.0)
                val seen = mutableSetOf(memberId.trim().lowercase())
                amounts.forEachIndexed { index, commissionAmount ->
                    if (sponsorId.isNotBlank() && seen.add(sponsorId.lowercase())) {
                        val sponsor = repository.getMemberDirect(sponsorId)
                        if (sponsor != null && !sponsor.isAdmin) {
                            val level = index + 1
                            recordSchemeCommission(
                                sponsor.memberId,
                                commissionAmount,
                                startDate,
                                "AUTO_PLAN:${memberId.trim()}:${startDate.trim()}:500x24:L$level"
                            )
                            sponsorId = sponsor.sponsorId.orEmpty().trim()
                        } else {
                            sponsorId = ""
                        }
                    } else {
                        sponsorId = ""
                    }
                }
            }
            val url = googleSheetConfig.value?.webAppUrl ?: ""
            if (url.isNotBlank()) {
                _syncMessage.value = "New plan activated for $memberId! Syncing..."
                triggerGoogleSheetsSync()
            } else {
                _syncMessage.value = "✅ New plan activated for $memberId!"
            }
            onComplete()
        }
    }

    fun updateMemberStatus(memberId: String, newStatus: String) {
        viewModelScope.launch {
            val member = repository.getMemberDirect(memberId)
            if (member != null) {
                val updated = member.copy(status = newStatus)
                repository.updateMember(updated)

                repository.addAuditLog(
                    "Admin Manager",
                    "Updated Member ${member.name} ($memberId) status to $newStatus"
                )

                val url = googleSheetConfig.value?.webAppUrl ?: ""
                if (url.isNotBlank()) {
                    _syncMessage.value = "Member $memberId status updated to $newStatus! Syncing with Google Sheets..."
                    triggerGoogleSheetsSync()
                } else {
                    _syncMessage.value = "✅ Member $memberId status updated to $newStatus!"
                }
            }
        }
    }

    fun updateInstallmentStatus(
        installment: InstallmentEntity,
        newStatus: String,
        paymentDate: String?,
        txnNumber: String?,
        remarks: String?
    ) {
        viewModelScope.launch {
            val updated = installment.copy(
                status = newStatus,
                paymentDate = if (newStatus == "Paid") (paymentDate ?: "09-08-2026") else null,
                transactionNumber = if (newStatus == "Paid") (txnNumber ?: "TXN${System.currentTimeMillis() % 100000}") else null,
                remarks = remarks
            )
            repository.updateInstallment(updated)
            
            // Log this action
            repository.addAuditLog(
                "Admin Manager", 
                "Updated Installment ${installment.monthNumber} (Plan ${installment.planId}) to $newStatus"
            )

            val url = googleSheetConfig.value?.webAppUrl ?: ""
            if (url.isNotBlank()) {
                _syncMessage.value = "Payment status updated for Month ${installment.monthNumber}! Syncing..."
                triggerGoogleSheetsSync()
            } else {
                _syncMessage.value = "✅ Payment status updated for Month ${installment.monthNumber}!"
            }
        }
    }

    fun updateGoogleSheetUrl(url: String) {
        val normalizedUrl = url.trim()
        val validUrl = normalizedUrl.startsWith("https://script.google.com/macros/s/") &&
            normalizedUrl.endsWith("/exec")
        if (!validUrl) {
            _loginError.value = if (_language.value == "hi") {
                "कृपया सही Apps Script Web App URL डालें, जो /exec पर समाप्त हो।"
            } else {
                "Enter a valid Apps Script Web App URL ending in /exec."
            }
            return
        }
        viewModelScope.launch {
            val existing = repository.googleSheetConfig.firstOrNull() ?: GoogleSheetConfigEntity()
            repository.saveGoogleSheetConfig(existing.copy(webAppUrl = normalizedUrl))
            _loginError.value = if (_language.value == "hi") {
                "Google Sheet URL सेव हो गया। अब एडमिन लॉगिन करें।"
            } else {
                "Google Sheet URL saved. You can now sign in as admin."
            }
        }
    }

    fun triggerGoogleSheetsSync() {
        if (_isSyncing.value == true) return
        viewModelScope.launch {
            val config = repository.googleSheetConfig.firstOrNull() ?: googleSheetConfig.value
            val targetUrl = config?.webAppUrl?.takeIf { it.isNotBlank() }
            if (targetUrl == null) {
                _syncMessage.value = if (_language.value == "hi") {
                    "⚠️ सही Google Sheet Web App URL सेट होने तक डेटा सिंक नहीं होगा।"
                } else {
                    "⚠️ Configure the correct Google Sheet Web App URL before syncing."
                }
                return@launch
            }

            val adminToken = getApplication<Application>().getSharedPreferences("admin_prefs", android.content.Context.MODE_PRIVATE).getString("admin_session_token", "").orEmpty()
            if (adminToken.isBlank()) {
                _syncMessage.value = "Admin sign-in required before changing Google Sheet records."
                return@launch
            }
            _isSyncing.value = true
            _syncMessage.value = "Connecting & syncing with Google Sheets..."

            try {
                val members = repository.getAllMembersDirect()
                val plans = repository.getAllPlansDirect()
                val installments = repository.getAllInstallmentsDirect()
                val winners = _allWinners.value
                val announcements = _announcements.value

                val assets = repository.getAllAssetsDirect()
                val sips = repository.getAllSipTransactionsDirect()
                val result = syncManager.syncWithGoogleSheets(targetUrl, members, plans, installments, winners, announcements, assets, sips, getApplication<Application>().getSharedPreferences("admin_prefs", android.content.Context.MODE_PRIVATE).getString("admin_session_token", "").orEmpty())

                _isSyncing.value = false
                when (result) {
                    is SyncResult.Success -> {
                        _syncMessage.value = "✅ ${result.message}"
                        if (config != null) {
                            repository.saveGoogleSheetConfig(
                                config.copy(lastSyncedAt = "Just now")
                            )
                        }
                    }
                    is SyncResult.Error -> {
                        _syncMessage.value = "⚠️ Sheet Sync Note: ${result.errorMessage}"
                    }
                }
            } catch (e: Exception) {
                _isSyncing.value = false
                _syncMessage.value = "⚠️ Sheet Sync Note: ${e.localizedMessage}"
                android.util.Log.e("QuantumViewModel", "Sync exception in triggerGoogleSheetsSync", e)
            }
        }
    }

    fun syncAllTwoWay(onResult: ((Boolean, String) -> Unit)? = null) {
        viewModelScope.launch {
            val adminToken = getApplication<Application>().getSharedPreferences("admin_prefs", android.content.Context.MODE_PRIVATE).getString("admin_session_token", "").orEmpty()
            if (adminToken.isBlank()) {
                val message = "Administrator sign-in required."
                _syncMessage.value = message
                onResult?.invoke(false, message)
                return@launch
            }

            val config = repository.googleSheetConfig.firstOrNull()
            val url = config?.webAppUrl ?: ""

            if (url.isBlank()) {
                val err = "⚠️ Google Sheets Web App URL not configured."
                _syncMessage.value = err
                onResult?.invoke(false, err)
                return@launch
            }

            _isSyncing.value = true
            _syncMessage.value = "🔄 Step 1/2: Fetching latest edits from Google Sheet..."

            try {
                // Step 1: Pull from Google Sheet
                val fetchResult = syncManager.fetchDataFromSheet(url, adminToken)
                if (fetchResult.isFailure) {
                    _isSyncing.value = false
                    val message = fetchResult.exceptionOrNull()?.message ?: "Could not read Google Sheet."
                    _syncMessage.value = message
                    onResult?.invoke(false, message)
                    return@launch
                }
                val latestSheetData = fetchResult.getOrNull()
                if (latestSheetData == null) {
                    _isSyncing.value = false
                    _syncMessage.value = "Google Sheet returned no data."
                    onResult?.invoke(false, _syncMessage.value!!)
                    return@launch
                }
                repository.clearSheetManagedData()
                parseAndApplySheetData(latestSheetData)

                _syncMessage.value = "🔄 Step 2/2: Pushing updated data to Google Sheet..."
                // Step 2: Push local DB to Google Sheet
                val members = repository.getAllMembersDirect()
                val plans = repository.getAllPlansDirect()
                val installments = repository.getAllInstallmentsDirect()
                val winners = _allWinners.value
                val announcements = _announcements.value

                val assets = repository.getAllAssetsDirect()
                val sips = repository.getAllSipTransactionsDirect()
                val pushResult = syncManager.syncWithGoogleSheets(url, members, plans, installments, winners, announcements, assets, sips, getApplication<Application>().getSharedPreferences("admin_prefs", android.content.Context.MODE_PRIVATE).getString("admin_session_token", "").orEmpty())
                _isSyncing.value = false

                when (pushResult) {
                    is SyncResult.Success -> {
                        val msg = "✅ 2-Way Sync Completed Successfully! (Google Sheet <-> App)"
                        _syncMessage.value = msg
                        if (config != null) {
                            repository.saveGoogleSheetConfig(config.copy(lastSyncedAt = "Just now"))
                        }
                        onResult?.invoke(true, msg)
                    }
                    is SyncResult.Error -> {
                        val msg = "⚠️ Sync Note: ${pushResult.errorMessage}"
                        _syncMessage.value = msg
                        onResult?.invoke(false, msg)
                    }
                }
            } catch (e: Exception) {
                _isSyncing.value = false
                val msg = "⚠️ 2-Way Sync failed: ${e.localizedMessage}"
                _syncMessage.value = msg
                onResult?.invoke(false, msg)
            }
        }
    }

    fun initializeAllSheetsInGoogleSheet(onResult: ((Boolean, String) -> Unit)? = null) {
        viewModelScope.launch {
            val adminToken = getApplication<Application>().getSharedPreferences("admin_prefs", android.content.Context.MODE_PRIVATE).getString("admin_session_token", "").orEmpty()
            if (adminToken.isBlank()) {
                val message = "Administrator sign-in required."
                _syncMessage.value = message
                onResult?.invoke(false, message)
                return@launch
            }

            val config = repository.googleSheetConfig.firstOrNull()
            val url = config?.webAppUrl ?: ""

            if (url.isBlank()) {
                val err = if (_language.value == "hi") "⚠️ कृपया पहले गूगल शीट वेब ऐप URL दर्ज करें।" else "⚠️ Please configure Google Sheets Web App URL first."
                _syncMessage.value = err
                onResult?.invoke(false, err)
                return@launch
            }

            _isSyncing.value = true
            _syncMessage.value = if (_language.value == "hi") "गूगल शीट में सभी 7 शीट्स बनाई जा रही हैं..." else "Creating/verifying all 7 tabs in Google Sheet..."

            try {
                val initResult = syncManager.initializeAllSheetsOnServer(url, adminToken)
                val fetchResult = syncManager.fetchDataFromSheet(url, adminToken)
                if (fetchResult.isFailure) {
                    _isSyncing.value = false
                    val message = fetchResult.exceptionOrNull()?.message ?: "Could not read the authoritative Google Sheet."
                    _syncMessage.value = message
                    onResult?.invoke(false, message)
                    return@launch
                }
                val latestSheetData = fetchResult.getOrNull()
                if (latestSheetData == null) {
                    _isSyncing.value = false
                    onResult?.invoke(false, "Google Sheet returned no data.")
                    return@launch
                }
                repository.clearSheetManagedData()
                parseAndApplySheetData(latestSheetData)

                val members = repository.getAllMembersDirect()
                val plans = repository.getAllPlansDirect()
                val installments = repository.getAllInstallmentsDirect()
                val winners = _allWinners.value
                val announcements = _announcements.value
                val assets = repository.getAllAssetsDirect()
                val sips = repository.getAllSipTransactionsDirect()

                val pushResult = syncManager.syncWithGoogleSheets(url, members, plans, installments, winners, announcements, assets, sips, getApplication<Application>().getSharedPreferences("admin_prefs", android.content.Context.MODE_PRIVATE).getString("admin_session_token", "").orEmpty())
                _isSyncing.value = false

                if (pushResult is SyncResult.Success && initResult is SyncResult.Success) {
                    val msg = if (_language.value == "hi") 
                        "✅ सभी 7 शीट्स (Members, Plans, Payments, Winners, Announcements, Assets, SIP_Transactions) सफलतापूर्वक बन गईं और सिंक हो गईं!" 
                    else 
                        "✅ All 7 sheets created and populated with data in Google Spreadsheet successfully!"
                    _syncMessage.value = msg
                    if (config != null) {
                        repository.saveGoogleSheetConfig(config.copy(lastSyncedAt = "Just now"))
                    }
                    onResult?.invoke(true, msg)
                } else {
                    val errMsg = (pushResult as? SyncResult.Error)?.errorMessage ?: (initResult as? SyncResult.Error)?.errorMessage ?: "Initialization error"
                    _syncMessage.value = errMsg
                    onResult?.invoke(false, errMsg)
                }
            } catch (e: Exception) {
                _isSyncing.value = false
                val err = "Error: ${e.localizedMessage}"
                _syncMessage.value = err
                onResult?.invoke(false, err)
            }
        }
    }

    fun syncFromGoogleSheet(onResult: ((Boolean, String) -> Unit)? = null) {
        viewModelScope.launch {
            val adminToken = getApplication<Application>().getSharedPreferences("admin_prefs", android.content.Context.MODE_PRIVATE).getString("admin_session_token", "").orEmpty()
            if (adminToken.isBlank()) {
                val message = "Administrator sign-in required."
                _syncMessage.value = message
                onResult?.invoke(false, message)
                return@launch
            }

            val config = repository.googleSheetConfig.firstOrNull()
            val url = config?.webAppUrl ?: ""

            if (url.isBlank()) {
                val err = if (_language.value == "hi") "⚠️ कृपया पहले गूगल शीट वेब ऐप URL दर्ज करें।" else "⚠️ Please configure Google Sheets URL first."
                _syncMessage.value = err
                onResult?.invoke(false, err)
                return@launch
            }

            _isSyncing.value = true
            _syncMessage.value = if (_language.value == "hi") "गूगल शीट से लाइव डेटा लाया जा रहा है..." else "Fetching live data from Google Sheets..."

            val result = syncManager.fetchDataFromSheet(url, getApplication<Application>().getSharedPreferences("admin_prefs", android.content.Context.MODE_PRIVATE).getString("admin_session_token", "").orEmpty())
            
            _isSyncing.value = false
            if (result.isSuccess) {
                try {
                    val json = result.getOrNull()
                    if (json != null) {
                        if (_isAdminLoggedIn.value) repository.clearSheetManagedData()
                        val summary = parseAndApplySheetData(json)
                        val msg = if (_language.value == "hi") 
                            "✅ गूगल शीट से डेटा सफलतापूर्वक आ गया!\n($summary)" 
                        else 
                            "✅ Data successfully fetched from Google Sheet!\n($summary)"
                        _syncMessage.value = msg
                        if (config != null) {
                            val timeStr = java.text.SimpleDateFormat("dd MMM yyyy, hh:mm a", java.util.Locale.getDefault()).format(java.util.Date())
                            repository.saveGoogleSheetConfig(config.copy(lastSyncedAt = timeStr))
                        }
                        onResult?.invoke(true, msg)
                    } else {
                        val msg = if (_language.value == "hi") "⚠️ शीट से खाली उत्तर मिला।" else "⚠️ Empty response from sheet."
                        _syncMessage.value = msg
                        onResult?.invoke(false, msg)
                    }
                } catch (e: Exception) {
                    val msg = "⚠️ Error processing sheet data: ${e.message}"
                    _syncMessage.value = msg
                    onResult?.invoke(false, msg)
                }
            } else {
                val msg = "⚠️ Failed to fetch from sheet: ${result.exceptionOrNull()?.message}"
                _syncMessage.value = msg
                onResult?.invoke(false, msg)
            }
        }
    }

    private suspend fun parseAndApplySheetData(json: org.json.JSONObject): String {
        val downlineArray = json.optJSONArray("downlineMembers")
        if (downlineArray != null) {
            _memberDownlineMembers.value = buildList {
                for (i in 0 until downlineArray.length()) {
                    val item = downlineArray.optJSONObject(i) ?: continue
                    val id = extractString(item, "memberId")
                    if (id.isBlank()) continue
                    add(MemberEntity(
                        memberId = id,
                        name = extractString(item, "name").ifBlank { "Member $id" },
                        mobile = "",
                        sponsorId = extractString(item, "sponsorId").ifBlank { null },
                        joiningDate = extractString(item, "joiningDate"),
                        passwordPin = "",
                        status = extractString(item, "status").ifBlank { "Active" }
                    ))
                }
            }
        } else if (_isAdminLoggedIn.value) {
            _memberDownlineMembers.value = emptyList()
        }

        val members = json.optJSONArray("members") ?: json.optJSONArray("memberList")
        val plans = json.optJSONArray("plans") ?: json.optJSONArray("planList")
        val payments = json.optJSONArray("payments") ?: json.optJSONArray("installments") ?: json.optJSONArray("paymentList")
        val winners = json.optJSONArray("winners") ?: json.optJSONArray("winnerList")
        val announcements = json.optJSONArray("announcements") ?: json.optJSONArray("announcementList")
        val assetsArray = json.optJSONArray("assets") ?: json.optJSONArray("assetList")
        val sipArray = json.optJSONArray("sip_transactions") ?: json.optJSONArray("sipTransactions") ?: json.optJSONArray("sips") ?: json.optJSONArray("sipList")
        
        var memberCount = 0
        var planCount = 0
        var paymentCount = 0
        var winnerCount = 0
        var announcementCount = 0
        var assetCount = 0
        var sipCount = 0

        if (members != null) {
            for (i in 0 until members.length()) {
                val m = members.getJSONObject(i)
                val mId = extractString(m, "memberId", "member_id", "id", "memberNo", "sNo", "serialNo", "सदस्यid", "सदस्यकोड", "क्र")
                val name = extractString(m, "name", "memberName", "member_name", "customerName", "नाम", "सदस्यनाम")
                val mobile = extractString(m, "mobile", "phone", "contact", "mobileNo", "फोन", "मोबाइल")
                val sponsorId = extractString(m, "sponsorId", "sponsor_id", "referralId", "referral_id", "sponsor", "referral", "refral", "स्पॉन्सर", "रेफरल")
                val jDate = extractString(m, "joiningDate", "joining_date", "date", "दिनांक", "तारीख")
                val pPin = extractString(m, "passwordPin", "password_pin", "pin", "password", "पासवर्ड", "पिन")
                val stat = extractString(m, "status", "Status", "स्थिति")
                val photoUri = extractString(m, "photoUri", "photo_uri", "profilePic", "profile_pic", "photo", "image", "avatar", "फोटो", "पिक")

                if (mId.isNotBlank()) {
                    val existing = repository.getMemberDirect(mId)
                    val memberToSave = existing?.copy(
                        name = name.ifBlank { existing.name },
                        mobile = mobile.ifBlank { existing.mobile },
                        sponsorId = sponsorId.ifBlank { existing.sponsorId ?: "" }.ifBlank { null },
                        joiningDate = jDate.ifBlank { existing.joiningDate },
                        passwordPin = pPin.ifBlank { existing.passwordPin },
                        status = stat.ifBlank { existing.status },
                        photoUri = if (photoUri.isNotBlank()) photoUri else existing.photoUri
                    ) ?: com.example.data.db.MemberEntity(
                        memberId = mId,
                        name = name.ifBlank { "Member $mId" },
                        mobile = mobile,
                        sponsorId = sponsorId.ifBlank { null },
                        joiningDate = jDate.ifBlank { "01-01-2026" },
                        passwordPin = pPin,
                        status = stat.ifBlank { "Active" },
                        photoUri = photoUri.ifBlank { null }
                    )
                    repository.insertMemberDirect(memberToSave)
                    memberCount++
                }
            }
        }

        if (plans != null) {
            val existingMembers = repository.getAllMembersDirect().associateBy { it.memberId }
            for (i in 0 until plans.length()) {
                val p = plans.getJSONObject(i)
                val planId = parseToLong(p, "planId", "plan_id", "id", default = (i + 1).toLong())
                val memberId = extractString(p, "memberId", "member_id", "memberNo", "id")
                if (planId != 0L && memberId.isNotBlank()) {
                    // A plan must reference a real member from the Members sheet.
                    // Never create placeholder members or credentials from plan rows.
                    if (existingMembers.containsKey(memberId)) {
                        try {
                            repository.insertPlanDirect(
                                com.example.data.db.PlanEntity(
                                    planId = planId,
                                    memberId = memberId,
                                    planNumber = p.optInt("planNumber", 1),
                                    monthlyAmount = parseToDouble(p, "monthlyAmount", "amount", "monthly_amount", default = 500.0),
                                    durationMonths = p.optInt("durationMonths", 24),
                                    startDate = extractString(p, "startDate", "start_date"),
                                    expectedCompletionDate = extractString(p, "expectedCompletionDate", "expected_completion_date", "endDate"),
                                    status = extractString(p, "status", "Status").ifBlank { "Active" }
                                )
                            )
                            planCount++
                        } catch (e: Exception) {
                            android.util.Log.e("QuantumViewModel", "Failed to insert plan $planId for member $memberId", e)
                        }
                    } else {
                        Log.w("QuantumViewModel", "Skipping orphan plan $planId: member $memberId is absent from Members sheet")
                    }
                }
            }
        }

        if (payments != null) {
            val existingMembers = repository.getAllMembersDirect().associateBy { it.memberId }
            val existingPlans = repository.getAllPlansDirect().associateBy { it.planId }
            val installmentsList = mutableListOf<com.example.data.db.InstallmentEntity>()
            for (i in 0 until payments.length()) {
                val pay = payments.getJSONObject(i)
                val instId = parseToLong(pay, "installmentId", "installment_id", "id", default = (i + 1).toLong())
                val planId = parseToLong(pay, "planId", "plan_id", default = 0L)
                val memberId = extractString(pay, "memberId", "member_id", "memberNo")
                
                if (instId != 0L && memberId.isNotBlank() &&
                    existingMembers.containsKey(memberId) && existingPlans.containsKey(planId)) {
                    installmentsList.add(
                        com.example.data.db.InstallmentEntity(
                            installmentId = instId,
                            planId = planId,
                            memberId = memberId,
                            monthNumber = pay.optInt("monthNumber", 1),
                            dueDate = extractString(pay, "dueDate", "due_date"),
                            amount = parseToDouble(pay, "amount", "amountPaid", default = 500.0),
                            status = extractString(pay, "status", "Status").ifBlank { "Pending" },
                            paymentDate = extractString(pay, "paymentDate", "payment_date").ifBlank { null },
                            transactionNumber = extractString(pay, "transactionNumber", "transaction_number", "txnNumber").ifBlank { null },
                            remarks = extractString(pay, "remarks", "note").ifBlank { null }
                        )
                    )
                    paymentCount++
                } else {
                    Log.w("QuantumViewModel", "Skipping orphan payment $instId: member or plan is missing from sheet data")
                }
            }
            if (installmentsList.isNotEmpty()) {
                try {
                    repository.insertInstallmentsDirect(installmentsList)
                } catch (e: Exception) {
                    android.util.Log.e("QuantumViewModel", "Failed to insert installments batch", e)
                }
            }
        }

        if (winners != null) {
            val winnerList = mutableListOf<WinnerModel>()
            var activeSheetWinner: WinnerModel? = null
            for (i in 0 until winners.length()) {
                val w = winners.getJSONObject(i)
                val mId = extractString(w, "memberId", "member_id", "id")
                val name = extractString(w, "name", "winnerName", "winner_name")
                val month = extractString(w, "monthName", "month", "month_name")
                val prize = extractString(w, "prizeAmount", "prize", "amount")
                val date = extractString(w, "dateAnnounced", "date", "date_announced")
                val remarks = extractString(w, "remarks", "note")
                if (mId.isNotBlank() && name.isNotBlank() && month.isNotBlank()) {
                    val parsedWinner = WinnerModel(
                        memberId = mId,
                        name = name,
                        monthName = month,
                        prizeAmount = prize,
                        dateAnnounced = date,
                        remarks = remarks
                    )
                    winnerList.add(parsedWinner)
                    if (w.optBoolean("isActive", false)) activeSheetWinner = parsedWinner
                    winnerCount++
                }
            }
            if (winnerList.isNotEmpty()) {
                persistWinners(winnerList, activeSheetWinner ?: winnerList.firstOrNull())
            } else {
                persistWinners(emptyList(), null)
            }
        }

        val tradingArray = json.optJSONArray("tradingTrades")
        if (tradingArray != null) {
            _tradingTrades.value = buildList {
                for (i in 0 until tradingArray.length()) {
                    val item = tradingArray.optJSONObject(i) ?: continue
                    add(TradingTradeModel(
                        tradeId = extractString(item, "tradeId"),
                        clientId = extractString(item, "clientId"),
                        clientName = extractString(item, "clientName"),
                        memberId = extractString(item, "memberId"),
                        referralMemberId = extractString(item, "referralMemberId"),
                        grossProfit = parseToDouble(item, "grossProfit"),
                        tradingCharges = parseToDouble(item, "tradingCharges"),
                        netProfit = parseToDouble(item, "netProfit"),
                        clientShare = parseToDouble(item, "clientShare"),
                        managementFee = parseToDouble(item, "managementFee"),
                        referralPool = parseToDouble(item, "referralPool"),
                        quantumRetainedFee = parseToDouble(item, "quantumRetainedFee"),
                        tradeDate = extractString(item, "tradeDate"),
                        remarks = extractString(item, "remarks")
                    ))
                }
            }
        }
        val commissionArray = json.optJSONArray("tradingCommissions")
        if (commissionArray != null) {
            _tradingCommissions.value = buildList {
                for (i in 0 until commissionArray.length()) {
                    val item = commissionArray.optJSONObject(i) ?: continue
                    add(TradingCommissionModel(
                        commissionId = extractString(item, "commissionId"),
                        tradeId = extractString(item, "tradeId"),
                        clientId = extractString(item, "clientId"),
                        referrerMemberId = extractString(item, "referrerMemberId"),
                        level = item.optInt("level"),
                        poolSharePercent = parseToDouble(item, "poolSharePercent"),
                        commissionAmount = parseToDouble(item, "commissionAmount"),
                        status = extractString(item, "status"),
                        date = extractString(item, "date"),
                        paidDate = extractString(item, "paidDate"),
                        paymentMethod = extractString(item, "paymentMethod"),
                        transactionNumber = extractString(item, "transactionNumber"),
                        paidAmount = parseToDouble(item, "paidAmount"),
                        balanceAmount = parseToDouble(item, "balanceAmount", default = parseToDouble(item, "commissionAmount"))
                    ))
                }
            }
        }

        val schemeCommissionArray = json.optJSONArray("schemeCommissions")
        if (schemeCommissionArray != null) {
            _schemeCommissions.value = buildList {
                for (i in 0 until schemeCommissionArray.length()) {
                    val item = schemeCommissionArray.optJSONObject(i) ?: continue
                    add(SchemeCommissionModel(
                        entryId = extractString(item, "entryId"),
                        memberId = extractString(item, "memberId"),
                        amount = parseToDouble(item, "amount"),
                        entryType = extractString(item, "entryType"),
                        date = extractString(item, "date"),
                        paymentMethod = extractString(item, "paymentMethod"),
                        transactionNumber = extractString(item, "transactionNumber"),
                        remarks = extractString(item, "remarks")
                    ))
                }
            }
        }

        val schemesArray = json.optJSONArray("schemes")
        if (schemesArray != null) {
            val loadedSchemes = mutableListOf<SchemeModel>()
            for (i in 0 until schemesArray.length()) {
                val item = schemesArray.optJSONObject(i) ?: continue
                val name = extractString(item, "name", "schemeName")
                if (name.isBlank()) continue
                loadedSchemes.add(
                    SchemeModel(
                        schemeId = extractString(item, "schemeId", "id"),
                        name = name,
                        monthlyAmount = parseToDouble(item, "monthlyAmount", "amount", default = 0.0),
                        durationMonths = item.optInt("durationMonths", 0),
                        expectedReturn = parseToDouble(item, "expectedReturn", "returnPercent", default = 0.0),
                        description = extractString(item, "description"),
                        status = extractString(item, "status").ifBlank { "Active" }
                    )
                )
            }
            _schemes.value = loadedSchemes
        }

        if (announcements != null && announcements.length() > 0) {
            val annList = mutableListOf<AnnouncementModel>()
            for (i in 0 until announcements.length()) {
                val a = announcements.getJSONObject(i)
                val id = extractString(a, "id", "announcementId", "announcement_id").ifBlank { "ANN_$i" }
                val title = extractString(a, "title", "heading")
                val message = extractString(a, "message", "body", "content")
                val datePosted = extractString(a, "datePosted", "date", "date_posted")
                val category = extractString(a, "category", "type").ifBlank { "Notice" }
                val isActive = a.optBoolean("isActive", true)
                val mustAck = a.optBoolean("mustAcknowledgeOnLogin", a.optBoolean("popupOnLogin", true))
                val author = extractString(a, "author").ifBlank { "Qurratulain Committee" }

                if (title.isNotBlank() || message.isNotBlank()) {
                    annList.add(
                        AnnouncementModel(
                            id = id,
                            title = title,
                            message = message,
                            datePosted = datePosted.ifBlank { "01-08-2026" },
                            category = category,
                            isActive = isActive,
                            mustAcknowledgeOnLogin = mustAck,
                            author = author
                        )
                    )
                    announcementCount++
                }
            }
            if (annList.isNotEmpty()) {
                val active = annList.firstOrNull { it.isActive } ?: annList.firstOrNull()
                persistAnnouncements(annList, active)
            }
        }

        if (assetsArray != null) {
            val assetList = mutableListOf<com.example.data.db.AssetEntity>()
            for (i in 0 until assetsArray.length()) {
                val a = assetsArray.getJSONObject(i)
                val id = extractString(a, "assetId", "asset_id", "id")
                val name = extractString(a, "assetName", "asset_name", "name")
                val cat = extractString(a, "category", "type")
                val price = parseToDouble(a, "livePrice", "price", default = 0.0)
                val updated = extractString(a, "lastUpdated", "updatedAt")
                val formula = extractString(a, "googleFinanceFormula", "formula", "google_finance_formula")
                val ticker = extractString(a, "tickerSymbol", "ticker", "symbol")

                if (id.isNotBlank() && name.isNotBlank()) {
                    val finalFormula = if (formula.isNotBlank()) formula else {
                        val auto = com.example.ui.screens.generateGoogleFinanceFormula(name, cat, ticker)
                        auto.first
                    }
                    val finalTicker = if (ticker.isNotBlank()) ticker else {
                        val auto = com.example.ui.screens.generateGoogleFinanceFormula(name, cat, ticker)
                        auto.second
                    }
                    assetList.add(
                        com.example.data.db.AssetEntity(
                            assetId = id,
                            assetName = name,
                            category = cat,
                            livePrice = price,
                            lastUpdated = updated,
                            googleFinanceFormula = finalFormula,
                            tickerSymbol = finalTicker
                        )
                    )
                    assetCount++
                }
            }

            try {
                repository.replaceAllAssets(assetList)
            } catch (e: Exception) {
                android.util.Log.e("QuantumViewModel", "Failed to replace assets", e)
            }
        }

        if (sipArray != null) {
            val sipList = mutableListOf<com.example.data.db.SipTransactionEntity>()
            for (i in 0 until sipArray.length()) {
                val t = sipArray.getJSONObject(i)
                val id = extractString(t, "transactionId", "id", "txnId")
                val mId = extractString(t, "memberId", "member_id")
                val aId = extractString(t, "assetId", "asset_id")
                val type = extractString(t, "type").ifBlank { "BUY" }
                val amount = parseToDouble(t, "amount", default = 0.0)
                val units = parseToDouble(t, "units", default = 0.0)
                val date = extractString(t, "date")
                val remarks = extractString(t, "remarks", "note")

                if (id.isNotBlank() && mId.isNotBlank() && aId.isNotBlank()) {
                    sipList.add(com.example.data.db.SipTransactionEntity(id, mId, aId, type, amount, units, date, remarks))
                    sipCount++
                }
            }

            try {
                repository.replaceAllSipTransactions(sipList)
            } catch (e: Exception) {
                android.util.Log.e("QuantumViewModel", "Failed to replace sip txns", e)
            }
        }

        return "$memberCount Members, $planCount Plans, $paymentCount Payments, $winnerCount Winners, $announcementCount Notices, $assetCount Assets, $sipCount SIPs"
    }

    private fun extractString(json: org.json.JSONObject, vararg keys: String): String {
        for (k in keys) {
            val v = json.optString(k, "").trim()
            if (v.isNotBlank() && v != "null" && v != "undefined") {
                return v
            }
        }
        val keyList = json.keys()
        val normalizedTargets = keys.map { it.lowercase().replace("[^a-z0-9]".toRegex(), "") }
        while (keyList.hasNext()) {
            val currentKey = keyList.next()
            val normalizedCurrent = currentKey.lowercase().replace("[^a-z0-9]".toRegex(), "")
            if (normalizedTargets.contains(normalizedCurrent)) {
                val v = json.optString(currentKey, "").trim()
                if (v.isNotBlank() && v != "null" && v != "undefined") {
                    return v
                }
            }
        }
        return ""
    }

    private fun parseToLong(obj: org.json.JSONObject, vararg keys: String, default: Long = 0L): Long {
        for (k in keys) {
            if (obj.has(k)) {
                val raw = obj.opt(k)
                if (raw is Number) return raw.toLong()
                if (raw is String) {
                    val digitsOnly = raw.replace(Regex("[^0-9]"), "")
                    if (digitsOnly.isNotBlank()) {
                        try {
                            return digitsOnly.toLong()
                        } catch (_: Exception) {}
                    }
                }
            }
        }
        val keyList = obj.keys()
        val normalizedTargets = keys.map { it.lowercase().replace("[^a-z0-9]".toRegex(), "") }
        while (keyList.hasNext()) {
            val currentKey = keyList.next()
            val normalizedCurrent = currentKey.lowercase().replace("[^a-z0-9]".toRegex(), "")
            if (normalizedTargets.contains(normalizedCurrent)) {
                val raw = obj.opt(currentKey)
                if (raw is Number) return raw.toLong()
                if (raw is String) {
                    val digitsOnly = raw.replace(Regex("[^0-9]"), "")
                    if (digitsOnly.isNotBlank()) {
                        try {
                            return digitsOnly.toLong()
                        } catch (_: Exception) {}
                    }
                }
            }
        }
        return default
    }

    private fun parseToDouble(obj: org.json.JSONObject, vararg keys: String, default: Double = 0.0): Double {
        for (k in keys) {
            if (obj.has(k)) {
                val raw = obj.opt(k)
                if (raw is Number) return raw.toDouble()
                if (raw is String) {
                    val clean = raw.replace("₹", "").replace(",", "").trim()
                    if (clean.isNotBlank()) {
                        try {
                            return clean.toDouble()
                        } catch (_: Exception) {}
                    }
                }
            }
        }
        val keyList = obj.keys()
        val normalizedTargets = keys.map { it.lowercase().replace("[^a-z0-9]".toRegex(), "") }
        while (keyList.hasNext()) {
            val currentKey = keyList.next()
            val normalizedCurrent = currentKey.lowercase().replace("[^a-z0-9]".toRegex(), "")
            if (normalizedTargets.contains(normalizedCurrent)) {
                val raw = obj.opt(currentKey)
                if (raw is Number) return raw.toDouble()
                if (raw is String) {
                    val clean = raw.replace("₹", "").replace(",", "").trim()
                    if (clean.isNotBlank()) {
                        try {
                            return clean.toDouble()
                        } catch (_: Exception) {}
                    }
                }
            }
        }
        return default
    }

    // Repayments & Audit Logs
    fun addAsset(asset: com.example.data.db.AssetEntity) {
        viewModelScope.launch(Dispatchers.IO) {
            repository.insertAsset(asset)
            addAuditLog("Added asset ${asset.assetName} (₹${asset.livePrice})", "Financial")
            triggerGoogleSheetsSync()
        }
    }

    fun updateAsset(asset: com.example.data.db.AssetEntity) {
        viewModelScope.launch(Dispatchers.IO) {
            repository.updateAsset(asset)
            addAuditLog("Updated asset ${asset.assetName} rate to ₹${asset.livePrice}", "Financial")
            triggerGoogleSheetsSync()
        }
    }

    fun deleteAsset(assetId: String, assetName: String = "") {
        viewModelScope.launch(Dispatchers.IO) {
            val prefs = getApplication<Application>().getSharedPreferences("admin_prefs", android.content.Context.MODE_PRIVATE)
            val token = prefs.getString("admin_session_token", "").orEmpty()
            val url = repository.googleSheetConfig.firstOrNull()?.webAppUrl.orEmpty()
            val server = syncManager.deleteSheetRecord(url, token, "ASSET", assetId)
            if (server.isFailure) {
                _syncMessage.value = server.exceptionOrNull()?.message ?: "Asset deletion failed."
                return@launch
            }
            repository.deleteAsset(assetId)
            addAuditLog("Deleted asset $assetName ($assetId)", "Financial")
        }
    }

    fun refreshLiveMarketRates() {
        viewModelScope.launch(Dispatchers.IO) {
            val currentAssets = repository.getAllAssetsDirect()
            if (currentAssets.isEmpty()) return@launch
            val today = java.text.SimpleDateFormat("dd-MM-yyyy HH:mm", java.util.Locale.getDefault()).format(java.util.Date())
            val updated = currentAssets.map { asset ->
                val deltaPercent = (-15..25).random() / 1000.0 // -1.5% to +2.5% market variation
                val newPrice = Math.max(1.0, Math.round(asset.livePrice * (1.0 + deltaPercent) * 100.0) / 100.0)
                asset.copy(livePrice = newPrice, lastUpdated = today)
            }
            repository.insertAssets(updated)
            addAuditLog("Updated live market rates for ${updated.size} assets", "Financial")
            triggerGoogleSheetsSync()
        }
    }

    fun addSipTransactions(transactions: List<com.example.data.db.SipTransactionEntity>) {
        viewModelScope.launch(Dispatchers.IO) {
            repository.insertSipTransactions(transactions)
            val count = transactions.size
            val mId = transactions.firstOrNull()?.memberId ?: "member"
            addAuditLog("Added $count SIP transaction(s) for $mId", "Financial")
            triggerGoogleSheetsSync()
        }
    }

    fun updateSipTransaction(transaction: com.example.data.db.SipTransactionEntity) {
        viewModelScope.launch(Dispatchers.IO) {
            repository.updateSipTransaction(transaction)
            addAuditLog("Updated SIP Txn ${transaction.transactionId} for ${transaction.memberId} (₹${transaction.amount})", "Financial")
            triggerGoogleSheetsSync()
        }
    }

    fun deleteSipTransaction(transactionId: String) {
        viewModelScope.launch(Dispatchers.IO) {
            val prefs = getApplication<Application>().getSharedPreferences("admin_prefs", android.content.Context.MODE_PRIVATE)
            val token = prefs.getString("admin_session_token", "").orEmpty()
            val url = repository.googleSheetConfig.firstOrNull()?.webAppUrl.orEmpty()
            val server = syncManager.deleteSheetRecord(url, token, "SIP", transactionId)
            if (server.isFailure) {
                _syncMessage.value = server.exceptionOrNull()?.message ?: "SIP deletion failed."
                return@launch
            }
            repository.deleteSipTransaction(transactionId)
            addAuditLog("Deleted SIP Txn $transactionId", "Financial")
        }
    }

    fun recordRepayment(
        memberId: String,
        planId: Long,
        amount: Double,
        paymentType: String,
        txnNumber: String,
        remarks: String?,
        onComplete: () -> Unit = {}
    ) {
        viewModelScope.launch {
            repository.recordRepayment(
                memberId = memberId,
                planId = planId,
                amount = amount,
                paymentType = paymentType,
                transactionNumber = txnNumber,
                remarks = remarks
            )
            onComplete()
        }
    }

    fun reverseRepayment(repayment: RepaymentEntity, onComplete: () -> Unit = {}) {
        viewModelScope.launch {
            repository.reverseRepayment(repayment)
            onComplete()
        }
    }

    fun addAuditLog(action: String, category: String = "Financial") {
        viewModelScope.launch {
            repository.addAuditLog("Admin Manager", action, category)
        }
    }

    fun clearSyncMessage() {
        _syncMessage.value = null
    }


    fun loadLifePlannerData(memberId: String, onResult: (String?) -> Unit) {
        viewModelScope.launch {
            val app = getApplication<Application>()
            val token = app.getSharedPreferences("member_prefs", android.content.Context.MODE_PRIVATE)
                .getString("member_session_token", "").orEmpty()
            val url = repository.googleSheetConfig.firstOrNull()?.webAppUrl.orEmpty()
            if (token.isBlank() || url.isBlank()) { onResult(null); return@launch }
            val result = syncManager.memberHealthAction(url, token, "PLANNER_GET_DATA")
            onResult(result.getOrNull()?.optString("data")?.takeIf { it.isNotBlank() && it != "null" })
        }
    }

    fun saveLifePlannerData(memberId: String, data: String) {
        viewModelScope.launch {
            val app = getApplication<Application>()
            val token = app.getSharedPreferences("member_prefs", android.content.Context.MODE_PRIVATE)
                .getString("member_session_token", "").orEmpty()
            val url = repository.googleSheetConfig.firstOrNull()?.webAppUrl.orEmpty()
            if (token.isBlank() || url.isBlank()) return@launch
            syncManager.memberHealthAction(url, token, "PLANNER_SAVE_DATA", org.json.JSONObject().put("data", data))
        }
    }

    fun loadMemberHealth(memberId: String) {
        viewModelScope.launch {
            val app = getApplication<Application>()
            val token = app.getSharedPreferences("member_prefs", android.content.Context.MODE_PRIVATE).getString("member_session_token", "").orEmpty()
            val url = repository.googleSheetConfig.firstOrNull()?.webAppUrl.orEmpty()
            if (token.isBlank() || url.isBlank()) { _healthMessage.value = "Health session unavailable. Please sign in again."; return@launch }
            val result = syncManager.memberHealthAction(url, token, "HEALTH_GET_DATA")
            if (result.isFailure) { _healthMessage.value = result.exceptionOrNull()?.message ?: "Health data could not be loaded."; return@launch }
            val json = result.getOrNull() ?: return@launch
            _healthProfile.value = parseHealthProfile(json.optJSONObject("profile"))
            _healthEntries.value = parseHealthEntries(json.optJSONArray("entries"))
            _healthMessage.value = ""
            syncManager.memberHealthAction(url, token, "HEALTH_TRACK_USAGE", org.json.JSONObject().put("activity","HEALTH_OPEN"))
        }
    }

    fun saveHealthProfile(profile: HealthProfile) {
        viewModelScope.launch {
            val app = getApplication<Application>()
            val token = app.getSharedPreferences("member_prefs", android.content.Context.MODE_PRIVATE).getString("member_session_token", "").orEmpty()
            val url = repository.googleSheetConfig.firstOrNull()?.webAppUrl.orEmpty()
            val fields = org.json.JSONObject().put("profile", org.json.JSONObject().apply {
                put("age", profile.age); put("heightCm", profile.heightCm); put("weightKg", profile.weightKg)
                put("targetWeightKg", profile.targetWeightKg); put("fitnessGoal", profile.fitnessGoal); put("activityLevel", profile.activityLevel)
            })
            val result = syncManager.memberHealthAction(url, token, "HEALTH_SAVE_PROFILE", fields)
            _healthMessage.value = if (result.isSuccess) "Health profile saved to Google Sheet." else (result.exceptionOrNull()?.message ?: "Profile save failed.")
            if (result.isSuccess) { _healthProfile.value = profile; loadMemberHealth(_currentUser.value?.memberId.orEmpty()) }
        }
    }

    fun saveHealthEntry(entry: HealthEntry) {
        viewModelScope.launch {
            val app = getApplication<Application>()
            val token = app.getSharedPreferences("member_prefs", android.content.Context.MODE_PRIVATE).getString("member_session_token", "").orEmpty()
            val url = repository.googleSheetConfig.firstOrNull()?.webAppUrl.orEmpty()
            val fields = org.json.JSONObject().put("entry", org.json.JSONObject().apply {
                put("recordId", entry.recordId); put("entryDate", entry.entryDate); put("category", entry.category)
                put("activity", entry.activity); put("value", entry.value); put("unit", entry.unit)
                put("durationMinutes", entry.durationMinutes); put("details", entry.details)
            })
            val result = syncManager.memberHealthAction(url, token, "HEALTH_SAVE_ENTRY", fields)
            _healthMessage.value = if (result.isSuccess) "Entry saved to Google Sheet." else (result.exceptionOrNull()?.message ?: "Entry save failed.")
            if (result.isSuccess) loadMemberHealth(_currentUser.value?.memberId.orEmpty())
        }
    }

    fun deleteHealthEntry(recordId: String) {
        viewModelScope.launch {
            val app = getApplication<Application>()
            val token = app.getSharedPreferences("member_prefs", android.content.Context.MODE_PRIVATE).getString("member_session_token", "").orEmpty()
            val url = repository.googleSheetConfig.firstOrNull()?.webAppUrl.orEmpty()
            val result = syncManager.memberHealthAction(url, token, "HEALTH_DELETE_ENTRY", org.json.JSONObject().put("recordId",recordId))
            _healthMessage.value = if (result.isSuccess) "Entry deleted." else (result.exceptionOrNull()?.message ?: "Delete failed.")
            if (result.isSuccess) loadMemberHealth(_currentUser.value?.memberId.orEmpty())
        }
    }

    fun loadHealthAdminOverview() {
        viewModelScope.launch {
            val prefs = getApplication<Application>().getSharedPreferences("admin_prefs", android.content.Context.MODE_PRIVATE)
            val token = prefs.getString("admin_session_token", "").orEmpty()
            val url = repository.googleSheetConfig.firstOrNull()?.webAppUrl.orEmpty()
            val result = syncManager.adminHealthAction(url, token, "HEALTH_ADMIN_OVERVIEW")
            result.getOrNull()?.let { j ->
                _healthAdminOverview.value = HealthAdminOverview(j.optInt("registeredMembers"),j.optInt("activeToday"),j.optInt("active7Days"),j.optInt("active30Days"),j.optInt("entriesToday"))
            }
            if (result.isFailure) _healthMessage.value = result.exceptionOrNull()?.message ?: "Admin Health report failed."
        }
    }

    fun loadHealthAdminMemberReport(memberId: String) {
        viewModelScope.launch {
            val prefs = getApplication<Application>().getSharedPreferences("admin_prefs", android.content.Context.MODE_PRIVATE)
            val token = prefs.getString("admin_session_token", "").orEmpty()
            val url = repository.googleSheetConfig.firstOrNull()?.webAppUrl.orEmpty()
            val result = syncManager.adminHealthAction(url, token, "HEALTH_ADMIN_MEMBER_REPORT", org.json.JSONObject().put("memberId",memberId))
            result.getOrNull()?.let { j ->
                _healthAdminMemberProfile.value = parseHealthProfile(j.optJSONObject("profile"))
                _healthAdminMemberEntries.value = parseHealthEntries(j.optJSONArray("entries"))
            }
            if (result.isFailure) _healthMessage.value = result.exceptionOrNull()?.message ?: "Member Health report failed."
        }
    }


    private fun parseHealthProfile(j: org.json.JSONObject?): HealthProfile {
        if (j == null) return HealthProfile()
        return HealthProfile(j.optInt("age",0),j.optDouble("heightCm",0.0),j.optDouble("weightKg",0.0),j.optDouble("targetWeightKg",0.0),j.optString("fitnessGoal",""),j.optString("activityLevel",""))
    }

    private fun parseHealthEntries(array: org.json.JSONArray?): List<HealthEntry> {
        if (array == null) return emptyList()
        return buildList {
            for (i in 0 until array.length()) {
                val j = array.optJSONObject(i) ?: continue
                add(HealthEntry(j.optString("recordId"),j.optString("entryDate"),j.optString("category"),j.optString("activity"),j.optDouble("value"),j.optString("unit"),j.optInt("durationMinutes"),j.optString("details")))
            }
        }
    }

}
