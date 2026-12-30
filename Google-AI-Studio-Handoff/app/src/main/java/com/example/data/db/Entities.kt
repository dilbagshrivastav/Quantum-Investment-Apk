package com.example.data.db

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "members",
    indices = [Index("sponsorId")]
)
data class MemberEntity(
    @PrimaryKey val memberId: String, // e.g. QI1001
    val name: String,
    val mobile: String,
    val sponsorId: String? = null,
    val joiningDate: String,
    val passwordPin: String,
    val isAdmin: Boolean = false,
    val status: String = "Active", // Active, Completed, Inactive
    val paidCommission: Double = 0.0,
    val photoUri: String? = null
)

@Entity(
    tableName = "plans",
    foreignKeys = [
        ForeignKey(
            entity = MemberEntity::class,
            parentColumns = ["memberId"],
            childColumns = ["memberId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("memberId")]
)
data class PlanEntity(
    @PrimaryKey(autoGenerate = true) val planId: Long = 0,
    val memberId: String,
    val planNumber: Int, // 1, 2, 3...
    val monthlyAmount: Double = 500.0,
    val durationMonths: Int = 24,
    val startDate: String,
    val expectedCompletionDate: String,
    val status: String = "Active" // Active, Completed, Not Started
)

@Entity(
    tableName = "installments",
    foreignKeys = [
        ForeignKey(
            entity = PlanEntity::class,
            parentColumns = ["planId"],
            childColumns = ["planId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("planId"), Index("memberId")]
)
data class InstallmentEntity(
    @PrimaryKey(autoGenerate = true) val installmentId: Long = 0,
    val planId: Long,
    val memberId: String,
    val monthNumber: Int, // 1 to 24
    val dueDate: String,
    val amount: Double = 500.0,
    val status: String = "Pending", // Paid, Pending, Unpaid
    val paymentDate: String? = null,
    val transactionNumber: String? = null,
    val remarks: String? = null
)

@Entity(tableName = "google_sheet_config")
data class GoogleSheetConfigEntity(
    @PrimaryKey val id: Int = 1,
    val webAppUrl: String = "",
    val sheetId: String = "",
    val autoSyncEnabled: Boolean = false,
    val lastSyncedAt: String = "Never"
)

@Entity(
    tableName = "repayments",
    indices = [Index("memberId"), Index("planId")]
)
data class RepaymentEntity(
    @PrimaryKey(autoGenerate = true) val repaymentId: Long = 0,
    val memberId: String,
    val planId: Long,
    val amount: Double,
    val repaymentDate: String,
    val transactionNumber: String,
    val paymentType: String = "Bank Transfer", // Bank Transfer, UPI, Cash, Cheque
    val status: String = "Completed", // Completed, Pending, Reversed
    val remarks: String? = null
)

@Entity(tableName = "audit_logs")
data class AuditLogEntity(
    @PrimaryKey(autoGenerate = true) val logId: Long = 0,
    val adminName: String,
    val date: String,
    val time: String,
    val action: String,
    val category: String = "Financial" // Financial, Member, Security, System
)

@Entity(tableName = "assets")
data class AssetEntity(
    @PrimaryKey val assetId: String,
    val assetName: String,
    val category: String, // e.g. Gold, Silver, Index Fund, Stock, Crypto
    val livePrice: Double = 0.0,
    val lastUpdated: String = "",
    val googleFinanceFormula: String = "",
    val tickerSymbol: String = ""
)

@Entity(
    tableName = "sip_transactions",
    indices = [Index("memberId"), Index("assetId")]
)
data class SipTransactionEntity(
    @PrimaryKey val transactionId: String,
    val memberId: String,
    val assetId: String,
    val type: String = "BUY", // BUY, SELL, DIVIDEND_REINVEST
    val amount: Double = 0.0,
    val units: Double = 0.0,
    val date: String = "",
    val remarks: String? = null
)
