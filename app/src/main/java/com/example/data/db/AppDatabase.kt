package com.example.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.sqlite.db.SupportSQLiteDatabase
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

@Database(
    entities = [
        MemberEntity::class,
        PlanEntity::class,
        InstallmentEntity::class,
        GoogleSheetConfigEntity::class,
        RepaymentEntity::class,
        AuditLogEntity::class,
        AssetEntity::class,
        SipTransactionEntity::class
    ],
    version = 9,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun memberDao(): MemberDao
    abstract fun planDao(): PlanDao
    abstract fun installmentDao(): InstallmentDao
    abstract fun googleSheetConfigDao(): GoogleSheetConfigDao
    abstract fun repaymentDao(): RepaymentDao
    abstract fun auditLogDao(): AuditLogDao
    abstract fun assetDao(): AssetDao
    abstract fun sipTransactionDao(): SipTransactionDao

    companion object {
        @Volatile
        private var INSTANCE: AppDatabase? = null

        fun getDatabase(context: Context, scope: CoroutineScope): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "quantum_investment_db"
                )
                    .addCallback(DatabaseCallback(scope))
                    .fallbackToDestructiveMigration()
                    .build()
                INSTANCE = instance
                instance
            }
        }

        private class DatabaseCallback(
            private val scope: CoroutineScope
        ) : RoomDatabase.Callback() {
            override fun onCreate(db: SupportSQLiteDatabase) {
                super.onCreate(db)
                INSTANCE?.let { database ->
                    scope.launch(Dispatchers.IO) {
                        populateDatabase(
                            database.memberDao(),
                            database.planDao(),
                            database.installmentDao(),
                            database.googleSheetConfigDao(),
                            database.repaymentDao(),
                            database.auditLogDao(),
                            database.assetDao(),
                            database.sipTransactionDao()
                        )
                    }
                }
            }
        }

        suspend fun populateDatabase(
            memberDao: MemberDao,
            planDao: PlanDao,
            installmentDao: InstallmentDao,
            googleSheetConfigDao: GoogleSheetConfigDao,
            repaymentDao: RepaymentDao,
            auditLogDao: AuditLogDao,
            assetDao: AssetDao? = null,
            sipTransactionDao: SipTransactionDao? = null
        ) {
            // Seed Admin Login Credentials
            val admin = MemberEntity(
                memberId = "ADMIN001",
                name = "Admin Manager",
                mobile = "9999999999",
                sponsorId = null,
                joiningDate = "01-01-2026",
                passwordPin = "admin123",
                isAdmin = true,
                status = "Active"
            )
            memberDao.insertMember(admin)

            // Seed Initial Members for Instant Login & Sync
            val initialMembers = listOf(
                MemberEntity("QI1001", "Aarav Sharma", "9876543210", null, "01-01-2026", "12345", false, "Active"),
                MemberEntity("QI1002", "Priya Patel", "9876543211", "QI1001", "05-01-2026", "12345", false, "Active"),
                MemberEntity("QI1003", "Rahul Verma", "9876543212", "QI1001", "10-01-2026", "12345", false, "Active"),
                MemberEntity("QI1004", "Sneha Singh", "9876543213", "QI1002", "15-01-2026", "12345", false, "Active"),
                MemberEntity("QI1005", "Ramesh Kumar", "9876543214", "QI1002", "20-01-2026", "12345", false, "Active"),
                MemberEntity("QI1006", "Mohammad Farooq", "9876543215", "QI1003", "25-01-2026", "12345", false, "Active")
            )
            initialMembers.forEach { m -> memberDao.insertMember(m) }

            // Seed Plans and Installments
            var planIdCounter = 1L
            var installmentIdCounter = 1L
            initialMembers.forEach { m ->
                val plan = PlanEntity(
                    planId = planIdCounter,
                    memberId = m.memberId,
                    planNumber = 1,
                    monthlyAmount = 500.0,
                    durationMonths = 24,
                    startDate = "01-01-2026",
                    expectedCompletionDate = "01-12-2027",
                    status = "Active"
                )
                planDao.insertPlan(plan)

                val installments = mutableListOf<InstallmentEntity>()
                val months = listOf("Jan 2026", "Feb 2026", "Mar 2026", "Apr 2026", "May 2026", "Jun 2026", "Jul 2026", "Aug 2026", "Sep 2026", "Oct 2026", "Nov 2026", "Dec 2026")
                for (monthIdx in 1..24) {
                    val mName = if (monthIdx <= 12) months[monthIdx - 1] else "Month $monthIdx"
                    val isPaid = monthIdx <= 7
                    val isCurrentMonth = monthIdx == 8
                    val status = when {
                        isPaid -> "Paid"
                        isCurrentMonth -> "Due"
                        else -> "Upcoming"
                    }
                    val payDate = if (isPaid) "05-0${monthIdx}-2026" else null
                    val txnNo = if (isPaid) "TXN_${m.memberId}_M$monthIdx" else null

                    installments.add(
                        InstallmentEntity(
                            installmentId = installmentIdCounter++,
                            planId = planIdCounter,
                            memberId = m.memberId,
                            monthNumber = monthIdx,
                            dueDate = "10-$mName",
                            amount = 500.0,
                            status = status,
                            paymentDate = payDate,
                            transactionNumber = txnNo,
                            remarks = if (isPaid) "Paid via UPI / Cash" else ""
                        )
                    )
                }
                installmentDao.insertInstallments(installments)
                planIdCounter++
            }

            // Seed Assets
            val initialAssets = listOf(
                AssetEntity("AST_GOLD", "Digital Gold 24K", "Gold", 7250.0, "24-08-2026", "=GOOGLEFINANCE(\"NSE:GOLDBEES\")", "NSE:GOLDBEES"),
                AssetEntity("AST_SILVER", "Digital Silver 999", "Silver", 88.5, "24-08-2026", "=GOOGLEFINANCE(\"NSE:SILVERBEES\")", "NSE:SILVERBEES"),
                AssetEntity("AST_NIFTY50", "Nifty 50 Index Fund", "Index Fund", 248.0, "24-08-2026", "=GOOGLEFINANCE(\"INDEXNSE:NIFTY_50\")", "INDEXNSE:NIFTY_50"),
                AssetEntity("AST_SMALLCAP", "Quantum Emerging Equity Fund", "Mutual Fund", 142.5, "24-08-2026", "=GOOGLEFINANCE(\"NSE:NIFTYBEES\")", "NSE:NIFTYBEES")
            )
            initialAssets.forEach { a -> assetDao?.insertAsset(a) }

            // Seed Google Sheet Config
            googleSheetConfigDao.insertOrUpdateConfig(
                GoogleSheetConfigEntity(
                    id = 1,
                    webAppUrl = "https://script.google.com/macros/s/AKfycbyq9r5DRSRjwxT4bL5eauRRDYr3hj1dY_7GbJFSpkw2DE8FhLFioRpWECOxLGgJT_fFqA/exec",
                    sheetId = "12VexQ3OnH7MI6P4DpU8grRSsEVdgK_YF2Ee7_oYLQhI",
                    autoSyncEnabled = true,
                    lastSyncedAt = "Ready for Sync"
                )
            )

            // Initial System Audit Log
            auditLogDao.insertAuditLog(
                AuditLogEntity(
                    adminName = "Admin Manager",
                    date = "01-01-2026",
                    time = "10:00 AM",
                    action = "System Database Initialized with Members, Plans & Live Google Sheet Sync",
                    category = "System"
                )
            )
        }
    }
}
