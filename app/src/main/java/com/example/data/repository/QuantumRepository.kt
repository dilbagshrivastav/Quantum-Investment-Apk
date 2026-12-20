package com.example.data.repository

import com.example.data.db.*
import kotlinx.coroutines.flow.Flow
import java.text.SimpleDateFormat
import java.util.*

class QuantumRepository(
    private val memberDao: MemberDao,
    private val planDao: PlanDao,
    private val installmentDao: InstallmentDao,
    private val googleSheetConfigDao: GoogleSheetConfigDao,
    private val repaymentDao: RepaymentDao,
    private val auditLogDao: AuditLogDao,
    private val assetDao: AssetDao,
    private val sipTransactionDao: SipTransactionDao
) {
    // Members
    val allMembers: Flow<List<MemberEntity>> = memberDao.getAllMembers()
    val totalMembersCount: Flow<Int> = memberDao.getTotalMembersCount()

    // Repayments & Audit Logs
    val allRepayments: Flow<List<RepaymentEntity>> = repaymentDao.getAllRepayments()
    val allAuditLogs: Flow<List<AuditLogEntity>> = auditLogDao.getAllAuditLogs()

    fun getMember(memberId: String): Flow<MemberEntity?> = memberDao.getMemberById(memberId)
    suspend fun getMemberDirect(memberId: String): MemberEntity? = memberDao.getMemberDirect(memberId)
    suspend fun getMemberByIdOrName(query: String): MemberEntity? = memberDao.getMemberByIdOrNameDirect(query)

    fun getDirectDownlines(sponsorId: String): Flow<List<MemberEntity>> = memberDao.getDirectDownlines(sponsorId)
    suspend fun getDirectDownlinesList(sponsorId: String): List<MemberEntity> = memberDao.getDirectDownlinesList(sponsorId)

    fun searchMembers(query: String): Flow<List<MemberEntity>> = memberDao.searchMembers(query)

    suspend fun getAllMembersDirect(): List<MemberEntity> = memberDao.getAllMembersDirect()
    suspend fun getAllPlansDirect(): List<PlanEntity> = planDao.getAllPlansDirect()
    suspend fun getAllInstallmentsDirect(): List<InstallmentEntity> = installmentDao.getAllInstallmentsDirect()

    suspend fun registerMember(
        name: String,
        mobile: String,
        sponsorId: String?,
        passwordPin: String,
        customMemberId: String? = null
    ): String {
        require(passwordPin.trim().length >= 4) { "A unique member PIN of at least 4 characters is required." }
        val existingIds = memberDao.getAllMemberIdsDirect().toSet()

        val memberId = if (!customMemberId.isNullOrBlank()) {
            val trimmedCustom = customMemberId.trim()
            if (existingIds.contains(trimmedCustom)) {
                throw IllegalArgumentException("Member ID '$trimmedCustom' is already registered! Please use another ID or leave blank.")
            }
            trimmedCustom
        } else {
            val maxExistingNum = existingIds
                .mapNotNull { id -> id.removePrefix("QI").trim().toIntOrNull() }
                .maxOrNull() ?: 0
            
            var nextNum = maxOf(1, maxExistingNum + 1)
            var newId = "QI" + String.format("%02d", nextNum)
            while (existingIds.contains(newId)) {
                nextNum++
                newId = "QI" + String.format("%02d", nextNum)
            }
            newId
        }

        val today = SimpleDateFormat("dd-MM-yyyy", Locale.getDefault()).format(Date())
        val member = MemberEntity(
            memberId = memberId,
            name = name.trim(),
            mobile = mobile.trim(),
            sponsorId = sponsorId?.trim()?.ifBlank { null },
            joiningDate = today,
            passwordPin = passwordPin.trim(),
            isAdmin = false,
            status = "Active"
        )
        memberDao.insertMember(member)

        // Automatically activate Plan #1 for newly registered member
        activateNewPlanForMember(
            memberId = memberId,
            startDate = today,
            monthlyAmount = 500.0,
            durationMonths = 24
        )

        return memberId
    }

    suspend fun updateMemberPaidCommission(memberId: String, paidAmount: Double, adminName: String = "Admin Manager") {
        val member = memberDao.getMemberDirect(memberId)
        if (member != null) {
            val updated = member.copy(paidCommission = paidAmount)
            memberDao.updateMember(updated)
            addAuditLog(
                adminName = adminName,
                action = "Updated Paid Referral Commission for Member ${member.name} ($memberId) to ₹${paidAmount.toInt()}",
                category = "Financial"
            )
        }
    }

    suspend fun updateMember(member: MemberEntity) {
        memberDao.updateMember(member)
    }

    suspend fun clearAllCachedMemberPins() {
        memberDao.clearAllCachedMemberPins()
    }

    suspend fun clearSheetManagedData() {
        memberDao.deleteAllMembers()
        repaymentDao.deleteAllRepayments()
        assetDao.deleteAllAssets()
        sipTransactionDao.deleteAllTransactions()
    }

    suspend fun retainOnlyMemberData(memberId: String) {
        memberDao.deleteAllMembersExcept(memberId)
        repaymentDao.deleteRepaymentsExceptMember(memberId)
        sipTransactionDao.deleteTransactionsExceptMember(memberId)
    }

    suspend fun deleteMember(memberId: String) {
        sipTransactionDao.deleteTransactionsForMember(memberId)
        installmentDao.deleteInstallmentsForMember(memberId)
        planDao.deletePlansForMember(memberId)
        repaymentDao.deleteRepaymentsForMember(memberId)
        memberDao.clearSponsorId(memberId)
        memberDao.deleteMemberById(memberId)
    }

    suspend fun purgeDemoData() {
        val demoIds = listOf("QI1002", "QI1003", "QI1004", "QI1005", "QI1006")
        demoIds.forEach { demoId ->
            sipTransactionDao.deleteTransactionsForMember(demoId)
            installmentDao.deleteInstallmentsForMember(demoId)
            planDao.deletePlansForMember(demoId)
            repaymentDao.deleteRepaymentsForMember(demoId)
            memberDao.clearSponsorId(demoId)
            memberDao.deleteMemberById(demoId)
        }
    }

    suspend fun deletePlan(planId: Long) {
        installmentDao.deleteInstallmentsForPlan(planId)
        repaymentDao.deleteRepaymentsForPlan(planId)
        planDao.deletePlanById(planId)
    }

    suspend fun insertPlanDirect(plan: PlanEntity): Long = planDao.insertPlan(plan)
    suspend fun insertInstallmentsDirect(installments: List<InstallmentEntity>) = installmentDao.insertInstallments(installments)
    suspend fun insertMemberDirect(member: MemberEntity) = memberDao.insertMember(member)

    // Plans
    val allPlans: Flow<List<PlanEntity>> = planDao.getAllPlans()

    fun getPlansForMember(memberId: String): Flow<List<PlanEntity>> = planDao.getPlansForMember(memberId)
    fun getPlanById(planId: Long): Flow<PlanEntity?> = planDao.getPlanById(planId)

    suspend fun activateNewPlanForMember(
        memberId: String,
        startDate: String,
        monthlyAmount: Double = 500.0,
        durationMonths: Int = 24
    ): Long {
        val lastPlanNum = planDao.getLatestPlanNumber(memberId) ?: 0
        val nextPlanNum = lastPlanNum + 1

        val plan = PlanEntity(
            memberId = memberId,
            planNumber = nextPlanNum,
            monthlyAmount = monthlyAmount,
            durationMonths = durationMonths,
            startDate = startDate,
            expectedCompletionDate = "$durationMonths Months",
            status = "Active"
        )

        val planId = planDao.insertPlan(plan)

        // Create 24 Installment Schedule
        val installments = (1..durationMonths).map { m ->
            InstallmentEntity(
                planId = planId,
                memberId = memberId,
                monthNumber = m,
                dueDate = "Month $m ($startDate)",
                amount = monthlyAmount,
                status = "Pending",
                paymentDate = null,
                transactionNumber = null,
                remarks = null
            )
        }
        installmentDao.insertInstallments(installments)

        return planId
    }

    // Installments
    val allInstallments: Flow<List<InstallmentEntity>> = installmentDao.getAllInstallments()

    fun getInstallmentsForPlan(planId: Long): Flow<List<InstallmentEntity>> =
        installmentDao.getInstallmentsForPlan(planId)

    fun getInstallmentsForMember(memberId: String): Flow<List<InstallmentEntity>> =
        installmentDao.getInstallmentsForMember(memberId)

    suspend fun updateInstallment(installment: InstallmentEntity) {
        installmentDao.updateInstallment(installment)

        val today = SimpleDateFormat("dd-MM-yyyy", Locale.getDefault()).format(Date())
        val timeNow = SimpleDateFormat("hh:mm a", Locale.getDefault()).format(Date())

        auditLogDao.insertAuditLog(
            AuditLogEntity(
                adminName = "Admin Manager",
                date = today,
                time = timeNow,
                action = "Updated Installment Month #${installment.monthNumber} for ${installment.memberId} to '${installment.status}' (Amt: ₹${installment.amount.toInt()}, Txn: ${installment.transactionNumber ?: "N/A"})",
                category = "Financial"
            )
        )

        // Check if all 24 months are paid, if so mark plan as Completed
        val allPlanInstallments = installmentDao.getInstallmentsForPlanDirect(installment.planId)
        val allPaid = allPlanInstallments.isNotEmpty() && allPlanInstallments.all { it.status == "Paid" }

        val plan = planDao.getPlanByIdDirect(installment.planId)
        if (plan != null) {
            val newStatus = if (allPaid) "Completed" else "Active"
            if (plan.status != newStatus) {
                planDao.updatePlan(plan.copy(status = newStatus))
                
                auditLogDao.insertAuditLog(
                    AuditLogEntity(
                        adminName = "Admin Manager",
                        date = today,
                        time = timeNow,
                        action = "Plan #${plan.planNumber} for ${plan.memberId} status updated to '$newStatus'",
                        category = "Member"
                    )
                )
            }
        }
    }

    // Repayments & Audit Logs Functions
    fun getRepaymentsForMember(memberId: String): Flow<List<RepaymentEntity>> =
        repaymentDao.getRepaymentsForMember(memberId)

    suspend fun recordRepayment(
        memberId: String,
        planId: Long,
        amount: Double,
        paymentType: String,
        transactionNumber: String,
        remarks: String?,
        adminName: String = "Admin Manager"
    ): Long {
        val today = SimpleDateFormat("dd-MM-yyyy", Locale.getDefault()).format(Date())
        val timeNow = SimpleDateFormat("hh:mm a", Locale.getDefault()).format(Date())

        val id = repaymentDao.insertRepayment(
            RepaymentEntity(
                memberId = memberId,
                planId = planId,
                amount = amount,
                repaymentDate = today,
                transactionNumber = transactionNumber,
                paymentType = paymentType,
                status = "Completed",
                remarks = remarks
            )
        )

        // Record Audit Log
        auditLogDao.insertAuditLog(
            AuditLogEntity(
                adminName = adminName,
                date = today,
                time = timeNow,
                action = "Processed Repayment ₹${amount.toInt()} for Member $memberId (Plan #$planId, Ref: $transactionNumber)",
                category = "Financial"
            )
        )

        return id
    }

    suspend fun reverseRepayment(repayment: RepaymentEntity, adminName: String = "Admin Manager") {
        val today = SimpleDateFormat("dd-MM-yyyy", Locale.getDefault()).format(Date())
        val timeNow = SimpleDateFormat("hh:mm a", Locale.getDefault()).format(Date())

        repaymentDao.updateRepayment(repayment.copy(status = "Reversed"))

        auditLogDao.insertAuditLog(
            AuditLogEntity(
                adminName = adminName,
                date = today,
                time = timeNow,
                action = "Reversed Repayment #${repayment.repaymentId} ₹${repayment.amount.toInt()} for Member ${repayment.memberId}",
                category = "Financial"
            )
        )
    }

    suspend fun addAuditLog(adminName: String, action: String, category: String = "General") {
        val today = SimpleDateFormat("dd-MM-yyyy", Locale.getDefault()).format(Date())
        val timeNow = SimpleDateFormat("hh:mm a", Locale.getDefault()).format(Date())

        auditLogDao.insertAuditLog(
            AuditLogEntity(
                adminName = adminName,
                date = today,
                time = timeNow,
                action = action,
                category = category
            )
        )
    }

    // Google Sheet Config
    val googleSheetConfig: Flow<GoogleSheetConfigEntity?> = googleSheetConfigDao.getConfig()

    suspend fun saveGoogleSheetConfig(config: GoogleSheetConfigEntity) {
        googleSheetConfigDao.insertOrUpdateConfig(config)
    }

    // --- Assets and SIP Transactions ---
    val allAssets = assetDao.getAllAssets()
    val allSipTransactions: Flow<List<SipTransactionEntity>> = sipTransactionDao.getAllTransactions()
    
    suspend fun getAllAssetsDirect(): List<AssetEntity> = assetDao.getAllAssetsDirect()
    suspend fun getAllSipTransactionsDirect(): List<SipTransactionEntity> = sipTransactionDao.getAllTransactionsDirect()
    
    fun getSipTransactionsForMember(memberId: String) = sipTransactionDao.getTransactionsForMember(memberId)
    
    suspend fun insertAsset(asset: AssetEntity) {
        assetDao.insertAsset(asset)
    }
    suspend fun updateAsset(asset: AssetEntity) {
        assetDao.insertAsset(asset)
    }
    suspend fun deleteAsset(assetId: String) {
        assetDao.deleteAsset(assetId)
    }
    suspend fun insertAssets(assets: List<AssetEntity>) {
        assetDao.insertAssets(assets)
    }
    suspend fun replaceAllAssets(assets: List<AssetEntity>) {
        assetDao.deleteAllAssets()
        if (assets.isNotEmpty()) {
            assetDao.insertAssets(assets)
        }
    }
    suspend fun insertSipTransaction(transaction: SipTransactionEntity) {
        sipTransactionDao.insertTransaction(transaction)
    }
    suspend fun insertSipTransactions(transactions: List<SipTransactionEntity>) {
        sipTransactionDao.insertTransactions(transactions)
    }
    suspend fun replaceAllSipTransactions(transactions: List<SipTransactionEntity>) {
        sipTransactionDao.deleteAllTransactions()
        if (transactions.isNotEmpty()) {
            sipTransactionDao.insertTransactions(transactions)
        }
    }
    suspend fun updateSipTransaction(transaction: SipTransactionEntity) {
        sipTransactionDao.updateTransaction(transaction)
    }
    suspend fun deleteSipTransaction(transactionId: String) {
        sipTransactionDao.deleteTransaction(transactionId)
    }
}
