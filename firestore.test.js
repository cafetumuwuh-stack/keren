const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_store_owner";
const BOB_UID = "bob_other_owner";

const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

before(async () => {
  const rules = fs.readFileSync("./firestore.rules", "utf8");
  testEnv = await initializeTestEnvironment({
    projectId: PROJECT_ID,
    firestore: {
      rules,
      host: emulatorHost,
      port: emulatorPort,
    },
  });
});

after(async () => {
  if (testEnv) {
    await testEnv.cleanup();
  }
});

beforeEach(async () => {
  if (testEnv) {
    await testEnv.clearFirestore();
  }
});

function sampleProduct(created) {
  return {
    sku: "BRG-001",
    name: "Kopi Susu Tumuwuh",
    category: "Bar & Kopi",
    unit: "Pcs",
    sellPrice: 28000,
    costPrice: 11000,
    stock: 20,
    minStock: 8,
    warehouseRack: "A-01",
    revenueCenter: "Bar",
    unitVolumeMl: 1000,
    cupDoseMl: 100,
    billingMode: "UNIT",
    createdAt: created,
    updatedAt: created,
  };
}

test("Unauthenticated user cannot read or write any store collection", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection(`users/${ALICE_UID}/products`).get());
  await assertFails(unauthDb.collection(`users/${ALICE_UID}/audit_logs`).get());
  await assertFails(unauthDb.collection(`users/${ALICE_UID}/login_history`).get());
  await assertFails(
    unauthDb.collection(`users/${ALICE_UID}/products`).doc("prod_1").set(sampleProduct(new Date(Date.now() - 1000)))
  );
});

test("Cross-user isolation: Bob cannot read or modify Alice's store data", async () => {
  const now = new Date(Date.now() - 5000);
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().collection(`users/${ALICE_UID}/products`).doc("prod_1").set(sampleProduct(now));
  });

  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  await assertFails(bobDb.collection(`users/${ALICE_UID}/products`).get());
  await assertFails(bobDb.collection(`users/${ALICE_UID}/audit_logs`).get());
  await assertFails(
    bobDb.collection(`users/${ALICE_UID}/products`).doc("prod_1").update({
      stock: 0,
      updatedAt: new Date(Date.now() - 1000),
    })
  );
});

test("Owner can create/update products with cup dosing, reject extra id field and immutable createdAt tampering", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = new Date(Date.now() - 10000);

  await assertSucceeds(
    aliceDb.collection(`users/${ALICE_UID}/products`).doc("prod_1").set(sampleProduct(created))
  );

  await assertSucceeds(
    aliceDb.collection(`users/${ALICE_UID}/products`).doc("prod_1").update({
      stock: 16,
      sellPrice: 30000,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  await assertFails(
    aliceDb.collection(`users/${ALICE_UID}/products`).doc("prod_1").update({
      createdAt: new Date(Date.now() - 500),
      updatedAt: new Date(Date.now() - 500),
    })
  );

  await assertFails(
    aliceDb.collection(`users/${ALICE_UID}/products`).doc("prod_2").set({
      ...sampleProduct(created),
      id: "prod_2",
    })
  );
});

test("Procurement workflow enforces terminal state lock after DITERIMA", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = new Date(Date.now() - 10000);

  await assertSucceeds(
    aliceDb.collection(`users/${ALICE_UID}/procurements`).doc("po_1").set({
      poNumber: "PO-2026-001",
      supplierName: "PT Nusantara",
      productId: "prod_1",
      productName: "Susu Barista",
      sku: "BRG-001",
      quantity: 20,
      unitCost: 22000,
      totalCost: 440000,
      status: "MENUNGGU_APPROVAL",
      requestedBy: "GDG01",
      approvedBy: "",
      shippingTracking: "",
      notes: "Restock susu",
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(
    aliceDb.collection(`users/${ALICE_UID}/procurements`).doc("po_1").update({
      status: "DITERIMA",
      approvedBy: "MGR01",
      shippingTracking: "JNE-123",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  await assertFails(
    aliceDb.collection(`users/${ALICE_UID}/procurements`).doc("po_1").update({
      status: "DISETUJUI",
      updatedAt: new Date(Date.now() - 500),
    })
  );
});

test("Sales, stock opnames, login history, audit logs, and revenue centers enforce append-only & schema constraints", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = new Date(Date.now() - 10000);

  await assertSucceeds(
    aliceDb.collection(`users/${ALICE_UID}/sales`).doc("sale_1").set({
      invoiceNo: "INV-001",
      cashierId: "KRY01",
      cashierName: "Sinta",
      customerName: "Meja 4",
      paymentMethod: "QRIS",
      revenueCenter: "Billiard",
      shift: 2,
      source: "POS",
      totalAmount: 120000,
      totalCost: 30000,
      itemCount: 2,
      itemsSummary: "Meja Billiard 1 Jam x2",
      createdAt: created,
      updatedAt: created,
    })
  );

  // Invalid shift (4) fails
  await assertFails(
    aliceDb.collection(`users/${ALICE_UID}/sales`).doc("sale_bad").set({
      invoiceNo: "INV-002",
      cashierId: "KRY01",
      cashierName: "Sinta",
      customerName: "Umum",
      paymentMethod: "Cash",
      revenueCenter: "Bar",
      shift: 4,
      source: "POS",
      totalAmount: 25000,
      totalCost: 10000,
      itemCount: 1,
      itemsSummary: "Espresso x1",
      createdAt: created,
      updatedAt: created,
    })
  );

  // Sales are append-only
  await assertFails(
    aliceDb.collection(`users/${ALICE_UID}/sales`).doc("sale_1").update({
      totalAmount: 0,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Opname & Audit Log create succeeds, update fails
  await assertSucceeds(
    aliceDb.collection(`users/${ALICE_UID}/stock_opnames`).doc("op_1").set({
      productId: "prod_1",
      sku: "BRG-001",
      productName: "Susu UHT",
      unit: "Karton",
      systemStock: 10,
      physicalStock: 9,
      variance: -1,
      unitCost: 22000,
      varianceValue: -22000,
      adjustmentApplied: true,
      notes: "1 karton bocor",
      performedBy: "GDG01",
      createdAt: created,
      updatedAt: created,
    })
  );
  await assertFails(
    aliceDb.collection(`users/${ALICE_UID}/stock_opnames`).doc("op_1").update({
      physicalStock: 10,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  await assertSucceeds(
    aliceDb.collection(`users/${ALICE_UID}/audit_logs`).doc("log_1").set({
      actorId: "MGR01",
      actorName: "Rendra",
      actorRole: "MANAJEMEN",
      action: "OPNAME_RECORD",
      targetType: "PRODUCT",
      targetId: "prod_1",
      summary: "Penyesuaian opname -1",
      deviceName: "Pixel",
      createdAt: created,
      updatedAt: created,
    })
  );
  await assertFails(
    aliceDb.collection(`users/${ALICE_UID}/audit_logs`).doc("log_1").delete()
  );

  await assertSucceeds(
    aliceDb.collection(`users/${ALICE_UID}/login_history`).doc("lh_1").set({
      staffId: "KRY01",
      fullName: "Sinta",
      role: "KARYAWAN",
      deviceName: "Samsung",
      status: "SUCCESS",
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(
    aliceDb.collection(`users/${ALICE_UID}/revenue_centers`).doc("rc_tenant_1").set({
      name: "Tenant Luar: Terrace Kopi",
      type: "TENANT",
      locationNote: "Area Teras Depan",
      active: true,
      createdAt: created,
      updatedAt: created,
    })
  );
});

test("Financial recap collections enforce owner isolation, date format, and schema rules", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const created = new Date(Date.now() - 10000);

  await assertSucceeds(
    aliceDb.collection(`users/${ALICE_UID}/master_menu`).doc("menu_americano").set({
      name: "Americano",
      segment: "MINUMAN",
      price: 18000,
      active: true,
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(
    aliceDb.collection(`users/${ALICE_UID}/daily_menu_sales`).doc("dms_1").set({
      dateKey: "2026-12-09",
      monthKey: "2026-12",
      menuName: "Americano",
      segment: "MINUMAN",
      unitPrice: 18000,
      cashQty: 5,
      qrisQty: 8,
      cashierId: "KRY01",
      cashierName: "Sinta Maharani",
      createdAt: created,
      updatedAt: created,
    })
  );

  // Invalid date format fails
  await assertFails(
    aliceDb.collection(`users/${ALICE_UID}/daily_menu_sales`).doc("dms_bad").set({
      dateKey: "09-12-2026",
      monthKey: "2026-12",
      menuName: "Americano",
      segment: "MINUMAN",
      unitPrice: 18000,
      cashQty: 1,
      qrisQty: 0,
      cashierId: "KRY01",
      cashierName: "Sinta",
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(
    aliceDb.collection(`users/${ALICE_UID}/daily_cash_ledger`).doc("2026-12-09").set({
      dateKey: "2026-12-09",
      monthKey: "2026-12",
      onlineAmount: 150000,
      minumanCash: 90000,
      minumanBank: 144000,
      billiardCash: 64000,
      billiardBank: 90000,
      expenseFee: 12000,
      expenseBahan: 180000,
      expenseLainnya: 25000,
      notes: "Input harian otomatis",
      recordedBy: "MGR01",
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(
    aliceDb.collection(`users/${ALICE_UID}/monthly_finance_inputs`).doc("2026-12").set({
      monthKey: "2026-12",
      gajiInsentif: 4500000,
      sewa: 3000000,
      listrikAirInternet: 1200000,
      pemasaranPromosi: 500000,
      perawatanPerlengkapan: 400000,
      biayaOperasionalLain: 250000,
      penyesuaianBilliardManual: 100000,
      penyusutanAset: 300000,
      pajakPersen: 0.5,
      perubahanModalKerja: 0,
      capex: 500000,
      bagiHasilPersen: 20.0,
      updatedBy: "MGR01",
      createdAt: created,
      updatedAt: created,
    })
  );

  // Cross-user isolation
  await assertFails(bobDb.collection(`users/${ALICE_UID}/monthly_finance_inputs`).get());
  await assertFails(bobDb.collection(`users/${ALICE_UID}/daily_cash_ledger`).get());
});

test("POS & Warehouse BOM collections enforce schema, closed-shift lock, and VOID immutability", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const created = new Date(Date.now() - 10000);
  const nowMillis = Date.now() - 5000;

  // Extended master_menu with GOR unit
  await assertSucceeds(
    aliceDb.collection(`users/${ALICE_UID}/master_menu`).doc("menu_gor_1jam").set({
      name: "Sewa Lapangan 1 Jam",
      segment: "GOR",
      businessUnit: "GOR",
      posCategory: "GOR",
      price: 75000,
      manualHpp: 0,
      active: true,
      everSold: false,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Ingredient & Menu Recipe
  await assertSucceeds(
    aliceDb.collection(`users/${ALICE_UID}/ingredients`).doc("ing_susu").set({
      name: "Susu UHT Barista",
      unit: "ml",
      packSizeQty: 12000,
      packPrice: 220000,
      costPerUnit: 18.33,
      stockQty: 2200,
      minStockQty: 3000,
      cupDose: 100,
      category: "Dairy",
      active: true,
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(
    aliceDb.collection(`users/${ALICE_UID}/menu_recipes`).doc("menu_latte__ing_susu").set({
      menuId: "menu_latte",
      menuName: "Latte",
      ingredientId: "ing_susu",
      ingredientName: "Susu UHT Barista",
      ingredientUnit: "ml",
      dosage: 140,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Shift open -> close -> locked!
  await assertSucceeds(
    aliceDb.collection(`users/${ALICE_UID}/shift_sessions`).doc("shift_1").set({
      staffId: "KRY01",
      userName: "Sinta Maharani",
      userRole: "KARYAWAN",
      shiftNumber: 2,
      openedAtMillis: nowMillis,
      openingCash: 200000,
      expectedCash: 200000,
      cashVariance: 0,
      cashSalesTotal: 0,
      qrisSalesTotal: 0,
      debitSalesTotal: 0,
      onlineSalesTotal: 0,
      bonCreatedTotal: 0,
      bonCashCollectedTotal: 0,
      bonNonCashCollectedTotal: 0,
      cashInTotal: 0,
      cashOutTotal: 0,
      transactionCount: 0,
      notes: "",
      status: "OPEN",
      deviceTag: "POS1",
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(
    aliceDb.collection(`users/${ALICE_UID}/shift_sessions`).doc("shift_1").update({
      closedAtMillis: nowMillis + 1000,
      closingPhysicalCash: 200000,
      status: "CLOSED",
      notes: "Cocok",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Once CLOSED, shift cannot be modified
  await assertFails(
    aliceDb.collection(`users/${ALICE_UID}/shift_sessions`).doc("shift_1").update({
      openingCash: 999999,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Cash movement append-only
  await assertSucceeds(
    aliceDb.collection(`users/${ALICE_UID}/shift_cash_movements`).doc("kas_1").set({
      shiftId: "shift_1",
      dateKey: "2026-12-10",
      monthKey: "2026-12",
      type: "KELUAR",
      category: "Bahan Baku",
      amount: 35000,
      notes: "Beli es batu darurat",
      staffId: "KRY01",
      staffName: "Sinta Maharani",
      shiftNumber: 2,
      recordedAtMillis: nowMillis,
      createdAt: created,
      updatedAt: created,
    })
  );
  await assertFails(
    aliceDb.collection(`users/${ALICE_UID}/shift_cash_movements`).doc("kas_1").delete()
  );

  // POS Transaction: BON -> LUNAS -> VOID -> Immutable after VOID
  await assertSucceeds(
    aliceDb.collection(`users/${ALICE_UID}/pos_transactions`).doc("pos_1").set({
      receiptNo: "#0012-POS1",
      dateKey: "2026-12-10",
      monthKey: "2026-12",
      shiftId: "shift_1",
      shiftNumber: 2,
      cashierId: "KRY01",
      cashierName: "Sinta Maharani",
      customerName: "Meja 2",
      subtotal: 62000,
      discountLabel: "",
      discountAmount: 0,
      total: 62000,
      hppTotal: 15000,
      hppIncomplete: false,
      grossProfit: 47000,
      status: "BON",
      primaryMethod: "BON",
      onlinePlatform: "",
      onlineCommission: 0,
      paidAmount: 0,
      remainingBon: 62000,
      cashTendered: 0,
      cashChange: 0,
      itemsJson: "[]",
      paymentsJson: "[]",
      voidReason: "",
      voidedBy: "",
      createdAtMillis: nowMillis,
      deviceTag: "POS1",
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(
    aliceDb.collection(`users/${ALICE_UID}/pos_transactions`).doc("pos_1").update({
      status: "VOID",
      voidReason: "Salah input order",
      voidedBy: "MGR01",
      voidedAtMillis: nowMillis + 2000,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // After VOID, cannot modify or un-void
  await assertFails(
    aliceDb.collection(`users/${ALICE_UID}/pos_transactions`).doc("pos_1").update({
      status: "LUNAS",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Stock mutation & POS settings
  await assertSucceeds(
    aliceDb.collection(`users/${ALICE_UID}/stock_mutations`).doc("mut_1").set({
      ingredientId: "ing_susu",
      ingredientName: "Susu UHT Barista",
      unit: "ml",
      type: "JUAL",
      qtyDelta: -100,
      stockBefore: 2200,
      stockAfter: 2100,
      unitCostSnapshot: 18.33,
      totalCostValue: 1833,
      supplierName: "",
      referenceId: "#0012-POS1",
      notes: "Penjualan",
      actorName: "Sinta",
      createdAtMillis: nowMillis,
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(
    aliceDb.collection(`users/${ALICE_UID}/pos_settings`).doc("pos_settings").set({
      managementPinHash: "0123456789abcdef0123456789abcdef0123456789abcdef0123456789abcdef",
      blockOutOfStock: true,
      maxCashierDiscountPercent: 10,
      shift12Allowance: 40000,
      shift3Allowance: 50000,
      gofoodCommissionPct: 20,
      grabfoodCommissionPct: 20,
      shopeefoodCommissionPct: 20,
      discountPresetsJson: "[]",
      receiptHeader: "TUMUWUH CAFE & BAR",
      receiptSubHeader: "Bandung",
      receiptFooter: "Terima kasih, sampai ketemu lagi",
      requireSoBeforeCloseShift: true,
      updatedBy: "MGR01",
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertFails(bobDb.collection(`users/${ALICE_UID}/pos_transactions`).get());
  await assertFails(bobDb.collection(`users/${ALICE_UID}/ingredients`).get());
  await assertFails(bobDb.collection(`users/${ALICE_UID}/pos_settings`).get());
});

test("Ingredient Stock Opname & Purchase Requisition workflow enforce schema, immutability, and terminal lock", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const created = new Date(Date.now() - 10000);
  const nowMillis = Date.now() - 5000;

  await assertSucceeds(
    aliceDb.collection(`users/${ALICE_UID}/ingredients`).doc("ing_susu_target").set({
      name: "Susu UHT Barista",
      unit: "ml",
      packSizeQty: 12000,
      packPrice: 220000,
      costPerUnit: 18.33,
      stockQty: 1700,
      minStockQty: 3000,
      targetStockQty: 12000,
      cupDose: 100,
      category: "Dairy",
      active: true,
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(
    aliceDb.collection(`users/${ALICE_UID}/ingredient_stock_opnames`).doc("so_1").set({
      shiftId: "shift_1",
      shiftNumber: 2,
      dateKey: "2026-12-12",
      monthKey: "2026-12",
      staffId: "KRY01",
      staffName: "Sinta Maharani",
      staffRole: "KARYAWAN",
      totalItems: 5,
      belowStandardCount: 1,
      itemsJson: "[]",
      notes: "SO Shift 2",
      createdAtMillis: nowMillis,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Stock opname submissions are append-only
  await assertFails(
    aliceDb.collection(`users/${ALICE_UID}/ingredient_stock_opnames`).doc("so_1").update({
      belowStandardCount: 0,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  const reqRef = aliceDb.collection(`users/${ALICE_UID}/purchase_requisitions`).doc("req_1");
  await assertSucceeds(
    reqRef.set({
      requestNumber: "DRAFT",
      status: "DRAFT",
      sourceType: "STOCK_OPNAME",
      sourceSoId: "so_1",
      sourceSummary: "Draft otomatis dari Stock Opname Shift 2",
      reason: "stok fisik 1.700 ml di bawah standar 3.000 ml.",
      itemsJson: "[]",
      totalEstimatedCost: 220000,
      totalActualCost: 0,
      createdByStaffId: "KRY01",
      createdByName: "Sinta Maharani",
      submittedByStaffId: "",
      submittedByName: "",
      decidedByStaffId: "",
      decidedByName: "",
      decisionNote: "",
      receivedByStaffId: "",
      receivedByName: "",
      supplierName: "",
      receiptNotes: "",
      cashMovementId: "",
      createdAtMillis: nowMillis,
      updatedAtMillis: nowMillis,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Transition DRAFT -> DIAJUKAN -> DISETUJUI -> BARANG_DITERIMA
  await assertSucceeds(
    reqRef.update({
      requestNumber: "#01",
      status: "DIAJUKAN",
      submittedByStaffId: "GDG01",
      submittedByName: "Budi Santoso",
      submittedAtMillis: nowMillis + 1000,
      updatedAtMillis: nowMillis + 1000,
      updatedAt: new Date(Date.now() - 3000),
    })
  );

  await assertSucceeds(
    reqRef.update({
      status: "DISETUJUI",
      decidedByStaffId: "MGR01",
      decidedByName: "Rendra",
      decidedAtMillis: nowMillis + 2000,
      updatedAtMillis: nowMillis + 2000,
      updatedAt: new Date(Date.now() - 2000),
    })
  );

  await assertSucceeds(
    reqRef.update({
      status: "BARANG_DITERIMA",
      totalActualCost: 220000,
      receivedByStaffId: "GDG01",
      receivedByName: "Budi Santoso",
      receivedAtMillis: nowMillis + 3000,
      supplierName: "PT Fresh Dairy",
      receiptNotes: "Barang lengkap",
      cashMovementId: "kas_1",
      updatedAtMillis: nowMillis + 3000,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Locked after BARANG_DITERIMA
  await assertFails(
    reqRef.update({
      status: "DITOLAK",
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertFails(reqRef.delete());
  await assertFails(bobDb.collection(`users/${ALICE_UID}/ingredient_stock_opnames`).get());
  await assertFails(bobDb.collection(`users/${ALICE_UID}/purchase_requisitions`).get());
});

