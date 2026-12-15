package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface NiagaLocalDao {

    // --- Remembered Accounts on Device ---
    @Query("SELECT * FROM remembered_accounts WHERE workspaceUid = :uid ORDER BY lastLoginMillis DESC")
    fun observeRememberedAccounts(uid: String): Flow<List<RememberedAccountRow>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertRememberedAccount(row: RememberedAccountRow)

    @Query("DELETE FROM remembered_accounts WHERE staffId = :staffId")
    suspend fun deleteRememberedAccount(staffId: String)

    // --- Staff Accounts ---
    @Query("SELECT * FROM local_staff_accounts WHERE userId = :uid ORDER BY role ASC, staffId ASC")
    fun observeStaffAccounts(uid: String): Flow<List<LocalStaffAccountRow>>

    @Query("SELECT * FROM local_staff_accounts WHERE userId = :uid AND staffId = :staffId LIMIT 1")
    suspend fun getStaffAccount(uid: String, staffId: String): LocalStaffAccountRow?

    @Query("SELECT COUNT(*) FROM local_staff_accounts WHERE userId = :uid")
    suspend fun countStaffAccounts(uid: String): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertStaffAccounts(rows: List<LocalStaffAccountRow>)

    // --- Products ---
    @Query("SELECT * FROM local_products WHERE userId = :uid ORDER BY name ASC")
    fun observeProducts(uid: String): Flow<List<LocalProductRow>>

    @Query("SELECT * FROM local_products WHERE userId = :uid ORDER BY name ASC")
    suspend fun getProductsSnapshot(uid: String): List<LocalProductRow>

    @Query("SELECT * FROM local_products WHERE id = :id AND userId = :uid LIMIT 1")
    suspend fun getProductById(uid: String, id: String): LocalProductRow?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertProducts(rows: List<LocalProductRow>)

    // --- Sales ---
    @Query("SELECT * FROM local_sales WHERE userId = :uid ORDER BY createdAtMillis DESC")
    fun observeSales(uid: String): Flow<List<LocalSaleRow>>

    @Query("SELECT * FROM local_sales WHERE userId = :uid ORDER BY createdAtMillis DESC")
    suspend fun getSalesSnapshot(uid: String): List<LocalSaleRow>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSales(rows: List<LocalSaleRow>)

    // --- Procurements ---
    @Query("SELECT * FROM local_procurements WHERE userId = :uid ORDER BY updatedAtMillis DESC")
    fun observeProcurements(uid: String): Flow<List<LocalProcurementRow>>

    @Query("SELECT * FROM local_procurements WHERE userId = :uid ORDER BY updatedAtMillis DESC")
    suspend fun getProcurementsSnapshot(uid: String): List<LocalProcurementRow>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertProcurements(rows: List<LocalProcurementRow>)

    // --- Stock Opnames ---
    @Query("SELECT * FROM local_opnames WHERE userId = :uid ORDER BY createdAtMillis DESC")
    fun observeOpnames(uid: String): Flow<List<LocalOpnameRow>>

    @Query("SELECT * FROM local_opnames WHERE userId = :uid ORDER BY createdAtMillis DESC")
    suspend fun getOpnamesSnapshot(uid: String): List<LocalOpnameRow>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertOpnames(rows: List<LocalOpnameRow>)

    // --- Login History ---
    @Query("SELECT * FROM local_login_history WHERE userId = :uid ORDER BY createdAtMillis DESC LIMIT 120")
    fun observeLoginHistory(uid: String): Flow<List<LocalLoginHistoryRow>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertLoginHistory(rows: List<LocalLoginHistoryRow>)

    // --- Audit Logs ---
    @Query("SELECT * FROM local_audit_logs WHERE userId = :uid ORDER BY createdAtMillis DESC LIMIT 200")
    fun observeAuditLogs(uid: String): Flow<List<LocalAuditLogRow>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAuditLogs(rows: List<LocalAuditLogRow>)

    // --- Revenue Centers ---
    @Query("SELECT * FROM local_revenue_centers WHERE userId = :uid ORDER BY createdAtMillis ASC")
    fun observeRevenueCenters(uid: String): Flow<List<LocalRevenueCenterRow>>

    @Query("SELECT * FROM local_revenue_centers WHERE userId = :uid ORDER BY createdAtMillis ASC")
    suspend fun getRevenueCentersSnapshot(uid: String): List<LocalRevenueCenterRow>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertRevenueCenters(rows: List<LocalRevenueCenterRow>)

    // --- Master Menu (Minuman & Billiard) ---
    @Query("SELECT * FROM local_master_menu WHERE userId = :uid ORDER BY segment DESC, name ASC")
    fun observeMasterMenu(uid: String): Flow<List<LocalMasterMenuRow>>

    @Query("SELECT * FROM local_master_menu WHERE userId = :uid ORDER BY segment DESC, name ASC")
    suspend fun getMasterMenuSnapshot(uid: String): List<LocalMasterMenuRow>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertMasterMenu(rows: List<LocalMasterMenuRow>)

    // --- Daily Menu Sales (Penjualan Harian) ---
    @Query("SELECT * FROM local_daily_menu_sales WHERE userId = :uid ORDER BY dateKey DESC, createdAtMillis DESC")
    fun observeDailyMenuSales(uid: String): Flow<List<LocalDailyMenuSaleRow>>

    @Query("SELECT * FROM local_daily_menu_sales WHERE userId = :uid ORDER BY dateKey DESC, createdAtMillis DESC")
    suspend fun getDailyMenuSalesSnapshot(uid: String): List<LocalDailyMenuSaleRow>

    @Query("SELECT * FROM local_daily_menu_sales WHERE userId = :uid AND dateKey = :dateKey")
    suspend fun getDailyMenuSalesByDate(uid: String, dateKey: String): List<LocalDailyMenuSaleRow>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertDailyMenuSales(rows: List<LocalDailyMenuSaleRow>)

    // --- Daily Cash Ledger (Data Cash / Data Bulan) ---
    @Query("SELECT * FROM local_daily_cash_ledger WHERE userId = :uid ORDER BY dateKey DESC")
    fun observeDailyCashLedgers(uid: String): Flow<List<LocalDailyCashLedgerRow>>

    @Query("SELECT * FROM local_daily_cash_ledger WHERE userId = :uid ORDER BY dateKey DESC")
    suspend fun getDailyCashLedgersSnapshot(uid: String): List<LocalDailyCashLedgerRow>

    @Query("SELECT * FROM local_daily_cash_ledger WHERE userId = :uid AND dateKey = :dateKey LIMIT 1")
    suspend fun getDailyCashByDate(uid: String, dateKey: String): LocalDailyCashLedgerRow?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertDailyCashLedgers(rows: List<LocalDailyCashLedgerRow>)

    // --- Monthly Finance Inputs (Input Bulanan) ---
    @Query("SELECT * FROM local_monthly_finance_inputs WHERE userId = :uid ORDER BY monthKey DESC")
    fun observeMonthlyFinanceInputs(uid: String): Flow<List<LocalMonthlyFinanceRow>>

    @Query("SELECT * FROM local_monthly_finance_inputs WHERE userId = :uid ORDER BY monthKey DESC")
    suspend fun getMonthlyFinanceInputsSnapshot(uid: String): List<LocalMonthlyFinanceRow>

    @Query("SELECT * FROM local_monthly_finance_inputs WHERE userId = :uid AND monthKey = :monthKey LIMIT 1")
    suspend fun getMonthlyFinanceByMonth(uid: String, monthKey: String): LocalMonthlyFinanceRow?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertMonthlyFinanceInputs(rows: List<LocalMonthlyFinanceRow>)

    // --- Ingredients (Bahan Baku) ---
    @Query("SELECT * FROM local_ingredients WHERE userId = :uid ORDER BY name ASC")
    fun observeIngredients(uid: String): Flow<List<LocalIngredientRow>>

    @Query("SELECT * FROM local_ingredients WHERE userId = :uid ORDER BY name ASC")
    suspend fun getIngredientsSnapshot(uid: String): List<LocalIngredientRow>

    @Query("SELECT * FROM local_ingredients WHERE userId = :uid AND id = :id LIMIT 1")
    suspend fun getIngredientById(uid: String, id: String): LocalIngredientRow?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertIngredients(rows: List<LocalIngredientRow>)

    // --- Menu Recipes (BOM) ---
    @Query("SELECT * FROM local_menu_recipes WHERE userId = :uid ORDER BY menuName ASC, ingredientName ASC")
    fun observeMenuRecipes(uid: String): Flow<List<LocalMenuRecipeRow>>

    @Query("SELECT * FROM local_menu_recipes WHERE userId = :uid")
    suspend fun getMenuRecipesSnapshot(uid: String): List<LocalMenuRecipeRow>

    @Query("DELETE FROM local_menu_recipes WHERE userId = :uid AND menuId = :menuId")
    suspend fun deleteRecipesForMenu(uid: String, menuId: String)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertMenuRecipes(rows: List<LocalMenuRecipeRow>)

    // --- Shift Sessions ---
    @Query("SELECT * FROM local_shift_sessions WHERE userId = :uid ORDER BY openedAtMillis DESC")
    fun observeShiftSessions(uid: String): Flow<List<LocalShiftSessionRow>>

    @Query("SELECT * FROM local_shift_sessions WHERE userId = :uid ORDER BY openedAtMillis DESC")
    suspend fun getShiftSessionsSnapshot(uid: String): List<LocalShiftSessionRow>

    @Query("SELECT * FROM local_shift_sessions WHERE userId = :uid AND id = :shiftId LIMIT 1")
    suspend fun getShiftSessionById(uid: String, shiftId: String): LocalShiftSessionRow?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertShiftSessions(rows: List<LocalShiftSessionRow>)

    // --- Shift Cash Movements ---
    @Query("SELECT * FROM local_shift_cash_movements WHERE userId = :uid ORDER BY recordedAtMillis DESC")
    fun observeShiftCashMovements(uid: String): Flow<List<LocalShiftCashMovementRow>>

    @Query("SELECT * FROM local_shift_cash_movements WHERE userId = :uid ORDER BY recordedAtMillis DESC")
    suspend fun getShiftCashMovementsSnapshot(uid: String): List<LocalShiftCashMovementRow>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertShiftCashMovements(rows: List<LocalShiftCashMovementRow>)

    // --- POS Transactions ---
    @Query("SELECT * FROM local_pos_transactions WHERE userId = :uid ORDER BY createdAtMillis DESC")
    fun observePosTransactions(uid: String): Flow<List<LocalPosTransactionRow>>

    @Query("SELECT * FROM local_pos_transactions WHERE userId = :uid ORDER BY createdAtMillis DESC")
    suspend fun getPosTransactionsSnapshot(uid: String): List<LocalPosTransactionRow>

    @Query("SELECT * FROM local_pos_transactions WHERE userId = :uid AND id = :txId LIMIT 1")
    suspend fun getPosTransactionById(uid: String, txId: String): LocalPosTransactionRow?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertPosTransactions(rows: List<LocalPosTransactionRow>)

    // --- Stock Mutations ---
    @Query("SELECT * FROM local_stock_mutations WHERE userId = :uid ORDER BY createdAtMillis DESC LIMIT 300")
    fun observeStockMutations(uid: String): Flow<List<LocalStockMutationRow>>

    @Query("SELECT * FROM local_stock_mutations WHERE userId = :uid ORDER BY createdAtMillis DESC")
    suspend fun getStockMutationsSnapshot(uid: String): List<LocalStockMutationRow>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertStockMutations(rows: List<LocalStockMutationRow>)

    // --- POS Store Settings ---
    @Query("SELECT * FROM local_pos_settings WHERE userId = :uid LIMIT 1")
    fun observePosSettings(uid: String): Flow<LocalStorePosSettingsRow?>

    @Query("SELECT * FROM local_pos_settings WHERE userId = :uid LIMIT 1")
    suspend fun getPosSettingsSnapshot(uid: String): LocalStorePosSettingsRow?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertPosSettings(row: LocalStorePosSettingsRow)

    // --- Ingredient Stock Opnames (SO Karyawan / Gudang) ---
    @Query("SELECT * FROM local_ingredient_opnames WHERE userId = :uid ORDER BY createdAtMillis DESC")
    fun observeIngredientOpnames(uid: String): Flow<List<LocalIngredientOpnameRow>>

    @Query("SELECT * FROM local_ingredient_opnames WHERE userId = :uid ORDER BY createdAtMillis DESC")
    suspend fun getIngredientOpnamesSnapshot(uid: String): List<LocalIngredientOpnameRow>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertIngredientOpnames(rows: List<LocalIngredientOpnameRow>)

    // --- Purchase Requisitions (Draft SO -> Diajukan -> Disetujui/Ditolak -> Barang Diterima) ---
    @Query("SELECT * FROM local_purchase_requisitions WHERE userId = :uid ORDER BY updatedAtMillis DESC")
    fun observePurchaseRequisitions(uid: String): Flow<List<LocalPurchaseRequisitionRow>>

    @Query("SELECT * FROM local_purchase_requisitions WHERE userId = :uid ORDER BY updatedAtMillis DESC")
    suspend fun getPurchaseRequisitionsSnapshot(uid: String): List<LocalPurchaseRequisitionRow>

    @Query("SELECT * FROM local_purchase_requisitions WHERE userId = :uid AND id = :id LIMIT 1")
    suspend fun getPurchaseRequisitionById(uid: String, id: String): LocalPurchaseRequisitionRow?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertPurchaseRequisitions(rows: List<LocalPurchaseRequisitionRow>)

    // --- Pending Offline Sync Count & Queries ---
    @Query(
        """
        SELECT (
            (SELECT COUNT(*) FROM local_staff_accounts WHERE userId = :uid AND pendingSync = 1) +
            (SELECT COUNT(*) FROM local_products WHERE userId = :uid AND pendingSync = 1) +
            (SELECT COUNT(*) FROM local_sales WHERE userId = :uid AND pendingSync = 1) +
            (SELECT COUNT(*) FROM local_procurements WHERE userId = :uid AND pendingSync = 1) +
            (SELECT COUNT(*) FROM local_opnames WHERE userId = :uid AND pendingSync = 1) +
            (SELECT COUNT(*) FROM local_login_history WHERE userId = :uid AND pendingSync = 1) +
            (SELECT COUNT(*) FROM local_audit_logs WHERE userId = :uid AND pendingSync = 1) +
            (SELECT COUNT(*) FROM local_revenue_centers WHERE userId = :uid AND pendingSync = 1) +
            (SELECT COUNT(*) FROM local_master_menu WHERE userId = :uid AND pendingSync = 1) +
            (SELECT COUNT(*) FROM local_daily_menu_sales WHERE userId = :uid AND pendingSync = 1) +
            (SELECT COUNT(*) FROM local_daily_cash_ledger WHERE userId = :uid AND pendingSync = 1) +
            (SELECT COUNT(*) FROM local_monthly_finance_inputs WHERE userId = :uid AND pendingSync = 1) +
            (SELECT COUNT(*) FROM local_ingredients WHERE userId = :uid AND pendingSync = 1) +
            (SELECT COUNT(*) FROM local_menu_recipes WHERE userId = :uid AND pendingSync = 1) +
            (SELECT COUNT(*) FROM local_shift_sessions WHERE userId = :uid AND pendingSync = 1) +
            (SELECT COUNT(*) FROM local_shift_cash_movements WHERE userId = :uid AND pendingSync = 1) +
            (SELECT COUNT(*) FROM local_pos_transactions WHERE userId = :uid AND pendingSync = 1) +
            (SELECT COUNT(*) FROM local_stock_mutations WHERE userId = :uid AND pendingSync = 1) +
            (SELECT COUNT(*) FROM local_pos_settings WHERE userId = :uid AND pendingSync = 1) +
            (SELECT COUNT(*) FROM local_ingredient_opnames WHERE userId = :uid AND pendingSync = 1) +
            (SELECT COUNT(*) FROM local_purchase_requisitions WHERE userId = :uid AND pendingSync = 1)
        )
        """
    )
    fun observePendingSyncCount(uid: String): Flow<Int>

    @Query("SELECT * FROM local_staff_accounts WHERE userId = :uid AND pendingSync = 1")
    suspend fun getPendingStaffAccounts(uid: String): List<LocalStaffAccountRow>

    @Query("SELECT * FROM local_products WHERE userId = :uid AND pendingSync = 1")
    suspend fun getPendingProducts(uid: String): List<LocalProductRow>

    @Query("SELECT * FROM local_sales WHERE userId = :uid AND pendingSync = 1")
    suspend fun getPendingSales(uid: String): List<LocalSaleRow>

    @Query("SELECT * FROM local_procurements WHERE userId = :uid AND pendingSync = 1")
    suspend fun getPendingProcurements(uid: String): List<LocalProcurementRow>

    @Query("SELECT * FROM local_opnames WHERE userId = :uid AND pendingSync = 1")
    suspend fun getPendingOpnames(uid: String): List<LocalOpnameRow>

    @Query("SELECT * FROM local_login_history WHERE userId = :uid AND pendingSync = 1")
    suspend fun getPendingLoginHistory(uid: String): List<LocalLoginHistoryRow>

    @Query("SELECT * FROM local_audit_logs WHERE userId = :uid AND pendingSync = 1")
    suspend fun getPendingAuditLogs(uid: String): List<LocalAuditLogRow>

    @Query("SELECT * FROM local_revenue_centers WHERE userId = :uid AND pendingSync = 1")
    suspend fun getPendingRevenueCenters(uid: String): List<LocalRevenueCenterRow>

    @Query("SELECT * FROM local_master_menu WHERE userId = :uid AND pendingSync = 1")
    suspend fun getPendingMasterMenu(uid: String): List<LocalMasterMenuRow>

    @Query("SELECT * FROM local_daily_menu_sales WHERE userId = :uid AND pendingSync = 1")
    suspend fun getPendingDailyMenuSales(uid: String): List<LocalDailyMenuSaleRow>

    @Query("SELECT * FROM local_daily_cash_ledger WHERE userId = :uid AND pendingSync = 1")
    suspend fun getPendingDailyCashLedgers(uid: String): List<LocalDailyCashLedgerRow>

    @Query("SELECT * FROM local_monthly_finance_inputs WHERE userId = :uid AND pendingSync = 1")
    suspend fun getPendingMonthlyFinanceInputs(uid: String): List<LocalMonthlyFinanceRow>

    @Query("SELECT * FROM local_ingredients WHERE userId = :uid AND pendingSync = 1")
    suspend fun getPendingIngredients(uid: String): List<LocalIngredientRow>

    @Query("SELECT * FROM local_menu_recipes WHERE userId = :uid AND pendingSync = 1")
    suspend fun getPendingMenuRecipes(uid: String): List<LocalMenuRecipeRow>

    @Query("SELECT * FROM local_shift_sessions WHERE userId = :uid AND pendingSync = 1")
    suspend fun getPendingShiftSessions(uid: String): List<LocalShiftSessionRow>

    @Query("SELECT * FROM local_shift_cash_movements WHERE userId = :uid AND pendingSync = 1")
    suspend fun getPendingShiftCashMovements(uid: String): List<LocalShiftCashMovementRow>

    @Query("SELECT * FROM local_pos_transactions WHERE userId = :uid AND pendingSync = 1")
    suspend fun getPendingPosTransactions(uid: String): List<LocalPosTransactionRow>

    @Query("SELECT * FROM local_stock_mutations WHERE userId = :uid AND pendingSync = 1")
    suspend fun getPendingStockMutations(uid: String): List<LocalStockMutationRow>

    @Query("SELECT * FROM local_pos_settings WHERE userId = :uid AND pendingSync = 1")
    suspend fun getPendingPosSettings(uid: String): List<LocalStorePosSettingsRow>

    @Query("SELECT * FROM local_ingredient_opnames WHERE userId = :uid AND pendingSync = 1")
    suspend fun getPendingIngredientOpnames(uid: String): List<LocalIngredientOpnameRow>

    @Query("SELECT * FROM local_purchase_requisitions WHERE userId = :uid AND pendingSync = 1")
    suspend fun getPendingPurchaseRequisitions(uid: String): List<LocalPurchaseRequisitionRow>
}
