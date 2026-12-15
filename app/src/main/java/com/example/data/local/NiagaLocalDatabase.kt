package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        RememberedAccountRow::class,
        LocalStaffAccountRow::class,
        LocalProductRow::class,
        LocalSaleRow::class,
        LocalProcurementRow::class,
        LocalOpnameRow::class,
        LocalLoginHistoryRow::class,
        LocalAuditLogRow::class,
        LocalRevenueCenterRow::class,
        LocalMasterMenuRow::class,
        LocalDailyMenuSaleRow::class,
        LocalDailyCashLedgerRow::class,
        LocalMonthlyFinanceRow::class,
        LocalIngredientRow::class,
        LocalMenuRecipeRow::class,
        LocalShiftSessionRow::class,
        LocalShiftCashMovementRow::class,
        LocalPosTransactionRow::class,
        LocalStockMutationRow::class,
        LocalStorePosSettingsRow::class,
        LocalIngredientOpnameRow::class,
        LocalPurchaseRequisitionRow::class
    ],
    version = 4,
    exportSchema = false
)
abstract class NiagaLocalDatabase : RoomDatabase() {
    abstract fun niagaLocalDao(): NiagaLocalDao

    companion object {
        @Volatile
        private var INSTANCE: NiagaLocalDatabase? = null

        fun getInstance(context: Context): NiagaLocalDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    NiagaLocalDatabase::class.java,
                    "niagaflow_tumuwuh_memory.db"
                )
                    .fallbackToDestructiveMigration(dropAllTables = true)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
