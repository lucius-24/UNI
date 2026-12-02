const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_unik_123";
const BOB_UID = "bob_other_456";

const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function validVehiclePayload(uid, ts) {
  return {
    userId: uid,
    modelName: "长安 UNI-K iDD 2022款",
    plateNumber: "渝A·D8862",
    locked: true,
    climateOn: false,
    targetTempC: 22,
    cabinTempC: 24,
    trunkOpen: false,
    windowsClosed: true,
    sunroofClosed: true,
    chargingActive: false,
    chargeLimitPercent: 90,
    evBatteryPercent: 86,
    evRangeKm: 112,
    fuelPercent: 74,
    totalRangeKm: 886,
    driveMode: "HEV",
    odometerKm: 26480,
    healthScore: 98,
    bleAutoUnlockEnabled: true,
    bleAutoLockEnabled: true,
    bleWelcomeLightEnabled: true,
    bleUnlockRssiThreshold: -62,
    boundBleDeviceName: "UNI-K_iDD_KEY",
    boundBleDeviceAddress: "AA:BB:CC:DD:EE:FF",
    createdAt: ts,
    updatedAt: ts,
  };
}

function validAppointmentPayload(uid, ts, notes) {
  const payload = {
    userId: uid,
    vehicleModel: "长安 UNI-K iDD 2022款",
    serviceType: "常规保养与三电检测",
    serviceCenter: "长安UNI引力中心·渝北旗舰站",
    scheduledDate: "2026-12-10",
    timeSlot: "上午 09:00-11:00",
    odometerKm: 26480,
    valetPickup: true,
    status: "BOOKED",
    estimatedCostCny: 680,
    createdAt: ts,
    updatedAt: ts,
  };
  if (notes !== undefined) {
    payload.notes = notes;
  }
  return payload;
}

function validUnlockLogPayload(uid, ts) {
  return {
    userId: uid,
    actionType: "BLE_AUTO_UNLOCK",
    summary: "蓝牙近场自动解锁已触发 (RSSI -58 dBm)",
    rssiDbm: -58,
    createdAt: ts,
  };
}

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

// --- 1. Unauthenticated Denials ---
test("Unauthenticated user cannot read or write any collection", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const ts = new Date(Date.now() - 2000);

  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("vehicles").get()
  );
  await assertFails(
    unauthDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("vehicles")
      .doc("unik_idd_2022")
      .set(validVehiclePayload(ALICE_UID, ts))
  );
  await assertFails(
    unauthDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("serviceAppointments")
      .get()
  );
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("unlockLogs").get()
  );
});

// --- 2. Vehicle State CRUD & Security Bounds ---
test("Owner can create, read, list, and partially update vehicle state; ghost fields and immutable edits fail", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = new Date(Date.now() - 10000);
  const docRef = aliceDb
    .collection("users")
    .doc(ALICE_UID)
    .collection("vehicles")
    .doc("unik_idd_2022");

  await assertSucceeds(docRef.set(validVehiclePayload(ALICE_UID, created)));
  await assertSucceeds(docRef.get());
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("vehicles").get()
  );

  // Partial remote control update
  await assertSucceeds(
    docRef.update({
      locked: false,
      climateOn: true,
      targetTempC: 21,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Partial BLE key settings update
  await assertSucceeds(
    docRef.update({
      bleAutoUnlockEnabled: true,
      bleUnlockRssiThreshold: -65,
      boundBleDeviceName: "UNI-K_BLE_01",
      boundBleDeviceAddress: "11:22:33:44:55:66",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject ghost field (Shadow Update Test)
  await assertFails(
    docRef.update({
      locked: true,
      isAdmin: true,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject immutable createdAt modification
  await assertFails(
    docRef.update({
      createdAt: new Date(Date.now() - 500),
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject out-of-range temperature
  await assertFails(
    docRef.update({
      targetTempC: 45,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject future tampered timestamp
  await assertFails(
    docRef.update({
      locked: true,
      updatedAt: new Date(Date.now() + 60000),
    })
  );

  // Reject including @DocumentId `id` key in create payload
  const badPayload = {
    ...validVehiclePayload(ALICE_UID, created),
    id: "bad_doc",
  };
  await assertFails(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("vehicles")
      .doc("bad_doc")
      .set(badPayload)
  );
});

// --- 3. Service Appointments CRUD, Terminal State Locking & Query Parity ---
test("Owner can book, edit, progress, and delete service appointments; terminal states are locked", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = new Date(Date.now() - 10000);
  const col = aliceDb
    .collection("users")
    .doc(ALICE_UID)
    .collection("serviceAppointments");

  // Create without optional notes
  await assertSucceeds(
    col.doc("appt_1").set(validAppointmentPayload(ALICE_UID, created))
  );

  // Create with optional notes
  await assertSucceeds(
    col
      .doc("appt_2")
      .set(validAppointmentPayload(ALICE_UID, created, "请检查左前胎压传感器"))
  );

  // Query parity (ordered by createdAt desc)
  await assertSucceeds(col.orderBy("createdAt", "desc").get());

  // Reject creating with non-BOOKED initial status (State Shortcutting)
  await assertFails(
    col.doc("appt_bad").set({
      ...validAppointmentPayload(ALICE_UID, created),
      status: "COMPLETED",
    })
  );

  // Edit booking details while BOOKED
  await assertSucceeds(
    col.doc("appt_1").update({
      scheduledDate: "2026-12-12",
      timeSlot: "下午 13:30-15:30",
      notes: "顺便更换空调滤芯",
      updatedAt: new Date(Date.now() - 2000),
    })
  );

  // Valid status progression: BOOKED -> IN_SERVICE -> COMPLETED
  await assertSucceeds(
    col.doc("appt_1").update({
      status: "IN_SERVICE",
      updatedAt: new Date(Date.now() - 1500),
    })
  );
  await assertSucceeds(
    col.doc("appt_1").update({
      status: "COMPLETED",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Terminal state lock: COMPLETED cannot be updated again
  await assertFails(
    col.doc("appt_1").update({
      status: "BOOKED",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Owner can delete their own appointment
  await assertSucceeds(col.doc("appt_1").delete());
});

// --- 4. Unlock Logs Immutability & Cross-User Isolation ---
test("Unlock logs are immutable and strictly isolated across users", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const ts = new Date(Date.now() - 5000);

  const aliceLogRef = aliceDb
    .collection("users")
    .doc(ALICE_UID)
    .collection("unlockLogs")
    .doc("log_1");

  await assertSucceeds(aliceLogRef.set(validUnlockLogPayload(ALICE_UID, ts)));
  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("unlockLogs")
      .orderBy("createdAt", "desc")
      .limit(20)
      .get()
  );

  // Logs cannot be updated after creation
  await assertFails(
    aliceLogRef.update({
      summary: "Tampered log",
    })
  );

  // Cross-user isolation: Bob cannot read or write Alice's data
  await assertFails(
    bobDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("unlockLogs")
      .doc("log_1")
      .get()
  );
  await assertFails(
    bobDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("vehicles")
      .doc("unik_idd_2022")
      .set(validVehiclePayload(ALICE_UID, ts))
  );
  await assertFails(
    bobDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("serviceAppointments")
      .get()
  );
});
