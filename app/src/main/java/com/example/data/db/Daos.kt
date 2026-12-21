package com.example.data.db

import androidx.room.*
import kotlinx.coroutines.flow.Flow

@Dao
interface MemberDao {
    @Query("SELECT * FROM members ORDER BY memberId ASC")
    fun getAllMembers(): Flow<List<MemberEntity>>

    @Query("SELECT * FROM members WHERE memberId = :id LIMIT 1")
    fun getMemberById(id: String): Flow<MemberEntity?>

    @Query("SELECT * FROM members WHERE memberId = :id LIMIT 1")
    suspend fun getMemberDirect(id: String): MemberEntity?

    @Query("SELECT * FROM members WHERE LOWER(memberId) = LOWER(:query) OR LOWER(name) = LOWER(:query) OR mobile = :query LIMIT 1")
    suspend fun getMemberByIdOrNameDirect(query: String): MemberEntity?

    @Query("SELECT * FROM members WHERE sponsorId = :sponsorId")
    fun getDirectDownlines(sponsorId: String): Flow<List<MemberEntity>>

    @Query("SELECT * FROM members WHERE sponsorId = :sponsorId")
    suspend fun getDirectDownlinesList(sponsorId: String): List<MemberEntity>

    @Query("SELECT * FROM members WHERE memberId LIKE '%' || :query || '%' OR name LIKE '%' || :query || '%' OR mobile LIKE '%' || :query || '%' OR sponsorId LIKE '%' || :query || '%'")
    fun searchMembers(query: String): Flow<List<MemberEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMember(member: MemberEntity)

    @Update
    suspend fun updateMember(member: MemberEntity)

    @Query("SELECT COUNT(*) FROM members WHERE isAdmin = 0")
    fun getTotalMembersCount(): Flow<Int>

    @Query("SELECT COUNT(*) FROM members WHERE isAdmin = 0")
    suspend fun getMemberCountDirect(): Int

    @Query("UPDATE members SET passwordPin = ''")
    suspend fun clearAllCachedMemberPins()

    @Query("SELECT memberId FROM members")
    suspend fun getAllMemberIdsDirect(): List<String>

    @Query("SELECT * FROM members ORDER BY memberId ASC")
    suspend fun getAllMembersDirect(): List<MemberEntity>

    @Query("DELETE FROM members")
    suspend fun deleteAllMembers()

    @Query("DELETE FROM members WHERE memberId != :memberId AND isAdmin = 0")
    suspend fun deleteAllMembersExcept(memberId: String)

    @Query("DELETE FROM members WHERE memberId = :memberId")
    suspend fun deleteMemberById(memberId: String)

    @Query("UPDATE members SET sponsorId = NULL WHERE sponsorId = :sponsorId")
    suspend fun clearSponsorId(sponsorId: String)
}

@Dao
interface PlanDao {
    @Query("DELETE FROM plans WHERE memberId != :memberId")
    suspend fun deletePlansExceptMember(memberId: String)

    @Query("SELECT * FROM plans WHERE memberId = :memberId ORDER BY planNumber ASC")
    fun getPlansForMember(memberId: String): Flow<List<PlanEntity>>

    @Query("SELECT * FROM plans WHERE planId = :planId LIMIT 1")
    fun getPlanById(planId: Long): Flow<PlanEntity?>

    @Query("SELECT * FROM plans WHERE planId = :planId LIMIT 1")
    suspend fun getPlanByIdDirect(planId: Long): PlanEntity?

    @Query("SELECT * FROM plans ORDER BY planId DESC")
    fun getAllPlans(): Flow<List<PlanEntity>>

    @Query("SELECT * FROM plans ORDER BY planId ASC")
    suspend fun getAllPlansDirect(): List<PlanEntity>

    @Query("SELECT MAX(planNumber) FROM plans WHERE memberId = :memberId")
    suspend fun getLatestPlanNumber(memberId: String): Int?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPlan(plan: PlanEntity): Long

    @Update
    suspend fun updatePlan(plan: PlanEntity)

    @Query("DELETE FROM plans WHERE planId = :planId")
    suspend fun deletePlanById(planId: Long)

    @Query("DELETE FROM plans WHERE memberId = :memberId")
    suspend fun deletePlansForMember(memberId: String)
}

@Dao
interface InstallmentDao {
    @Query("DELETE FROM installments WHERE memberId != :memberId")
    suspend fun deleteInstallmentsExceptMember(memberId: String)

    @Query("SELECT * FROM installments WHERE planId = :planId ORDER BY monthNumber ASC")
    fun getInstallmentsForPlan(planId: Long): Flow<List<InstallmentEntity>>

    @Query("SELECT * FROM installments WHERE planId = :planId ORDER BY monthNumber ASC")
    suspend fun getInstallmentsForPlanDirect(planId: Long): List<InstallmentEntity>

    @Query("SELECT * FROM installments WHERE memberId = :memberId ORDER BY monthNumber ASC")
    fun getInstallmentsForMember(memberId: String): Flow<List<InstallmentEntity>>

    @Query("SELECT * FROM installments ORDER BY installmentId DESC")
    fun getAllInstallments(): Flow<List<InstallmentEntity>>

    @Query("SELECT * FROM installments ORDER BY installmentId ASC")
    suspend fun getAllInstallmentsDirect(): List<InstallmentEntity>

    @Query("SELECT COUNT(*) FROM installments WHERE planId = :planId AND status = 'Paid'")
    fun getPaidMonthsCount(planId: Long): Flow<Int>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertInstallments(list: List<InstallmentEntity>)

    @Update
    suspend fun updateInstallment(installment: InstallmentEntity)

    @Query("DELETE FROM installments WHERE planId = :planId")
    suspend fun deleteInstallmentsForPlan(planId: Long)

    @Query("DELETE FROM installments WHERE memberId = :memberId")
    suspend fun deleteInstallmentsForMember(memberId: String)
}

@Dao
interface GoogleSheetConfigDao {
    @Query("SELECT * FROM google_sheet_config WHERE id = 1 LIMIT 1")
    fun getConfig(): Flow<GoogleSheetConfigEntity?>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertOrUpdateConfig(config: GoogleSheetConfigEntity)
}

@Dao
interface RepaymentDao {
    @Query("DELETE FROM repayments")
    suspend fun deleteAllRepayments()

    @Query("DELETE FROM repayments WHERE memberId != :memberId")
    suspend fun deleteRepaymentsExceptMember(memberId: String)
    @Query("SELECT * FROM repayments ORDER BY repaymentId DESC")
    fun getAllRepayments(): Flow<List<RepaymentEntity>>

    @Query("SELECT * FROM repayments ORDER BY repaymentId DESC")
    suspend fun getAllRepaymentsDirect(): List<RepaymentEntity>

    @Query("SELECT * FROM repayments WHERE memberId = :memberId ORDER BY repaymentId DESC")
    fun getRepaymentsForMember(memberId: String): Flow<List<RepaymentEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertRepayment(repayment: RepaymentEntity): Long

    @Update
    suspend fun updateRepayment(repayment: RepaymentEntity)

    @Query("DELETE FROM repayments WHERE memberId = :memberId")
    suspend fun deleteRepaymentsForMember(memberId: String)

    @Query("DELETE FROM repayments WHERE planId = :planId")
    suspend fun deleteRepaymentsForPlan(planId: Long)
}

@Dao
interface AuditLogDao {
    @Query("SELECT * FROM audit_logs ORDER BY logId DESC")
    fun getAllAuditLogs(): Flow<List<AuditLogEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAuditLog(log: AuditLogEntity): Long
}

@Dao
interface AssetDao {
    @Query("SELECT * FROM assets ORDER BY assetName ASC")
    fun getAllAssets(): Flow<List<AssetEntity>>

    @Query("SELECT * FROM assets ORDER BY assetName ASC")
    suspend fun getAllAssetsDirect(): List<AssetEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAsset(asset: AssetEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAssets(assets: List<AssetEntity>)

    @Query("DELETE FROM assets WHERE assetId = :id")
    suspend fun deleteAsset(id: String)

    @Query("DELETE FROM assets")
    suspend fun deleteAllAssets()
}

@Dao
interface SipTransactionDao {
    @Query("DELETE FROM sip_transactions WHERE memberId != :memberId")
    suspend fun deleteTransactionsExceptMember(memberId: String)
    @Query("SELECT * FROM sip_transactions WHERE UPPER(TRIM(memberId)) = UPPER(TRIM(:memberId)) OR UPPER(TRIM(memberId)) = UPPER(TRIM(REPLACE(:memberId, 'QI', ''))) OR 'QI' || UPPER(TRIM(memberId)) = UPPER(TRIM(:memberId)) ORDER BY date DESC, transactionId DESC")
    fun getTransactionsForMember(memberId: String): Flow<List<SipTransactionEntity>>

    @Query("SELECT * FROM sip_transactions ORDER BY date DESC, transactionId DESC")
    fun getAllTransactions(): Flow<List<SipTransactionEntity>>

    @Query("SELECT * FROM sip_transactions ORDER BY date DESC, transactionId DESC")
    suspend fun getAllTransactionsDirect(): List<SipTransactionEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTransaction(transaction: SipTransactionEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTransactions(transactions: List<SipTransactionEntity>)

    @Update
    suspend fun updateTransaction(transaction: SipTransactionEntity)

    @Query("DELETE FROM sip_transactions WHERE transactionId = :id")
    suspend fun deleteTransaction(id: String)

    @Query("DELETE FROM sip_transactions WHERE memberId = :memberId")
    suspend fun deleteTransactionsForMember(memberId: String)

    @Query("DELETE FROM sip_transactions")
    suspend fun deleteAllTransactions()
}
