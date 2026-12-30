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
            // Intentionally empty. The Google Sheet is the sole source of member,
            // plan, payment and asset records. Never seed demo users or credentials.
        }
    }
}
