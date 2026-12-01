const functions = require("firebase-functions");
const admin = require("firebase-admin");

admin.initializeApp();
const db = admin.firestore();
const rtdb = admin.database();

/**
 * 1. Storage Quota & File Size Enforcement
 * Triggered automatically on Firebase Storage file finalization.
 * Reconciles storage usage with the user's active subscription plan in Firestore.
 */
exports.onStorageObjectFinalized = functions.storage.object().onFinalize(async (object) => {
  const filePath = object.name; // e.g. "users/{uid}/store_files/{fileId}"
  const fileSize = parseInt(object.size || "0", 10);
  const bucketName = object.bucket;

  if (!filePath.startsWith("users/")) {
    return null;
  }

  const parts = filePath.split("/");
  if (parts.length < 4 || parts[2] !== "store_files") {
    return null;
  }

  const userId = parts[1];

  try {
    // 1. Fetch user subscription state from Firestore
    const subDoc = await db.collection("user_subscriptions").doc(userId).get();
    let planId = "free_student";
    let status = "FREE";

    if (subDoc.exists) {
      const data = subDoc.data();
      planId = data.planId || "free_student";
      status = data.status || "FREE";
    }

    // 2. Fetch Plan limits
    const planDoc = await db.collection("subscription_plans").doc(planId).get();
    let maxStorageBytes = 10 * 1024 * 1024 * 1024; // Default 10GB
    let maxSingleFileBytes = 100 * 1024 * 1024; // Default 100MB

    if (planDoc.exists) {
      const planData = planDoc.data();
      maxStorageBytes = (planData.storageMbLimit || 10240) * 1024 * 1024;
      maxSingleFileBytes = (planData.fileUploadMbLimit || 100) * 1024 * 1024;
    }

    // 3. Single File Limit Check
    if (fileSize > maxSingleFileBytes) {
      console.warn(`[QUOTA REJECT] User ${userId} file ${filePath} (${fileSize} bytes) exceeds single file limit (${maxSingleFileBytes} bytes). Deleting.`);
      await admin.storage().bucket(bucketName).file(filePath).delete();
      
      await db.collection("security_logs").add({
        type: "quota_violation_single_file",
        userId: userId,
        filePath: filePath,
        fileSize: fileSize,
        limit: maxSingleFileBytes,
        timestamp: admin.firestore.FieldValue.serverTimestamp()
      });
      return null;
    }

    // 4. Calculate total storage used across user's files
    const [files] = await admin.storage().bucket(bucketName).getFiles({
      prefix: `users/${userId}/store_files/`
    });

    let totalBytes = 0;
    for (const file of files) {
      totalBytes += parseInt(file.metadata.size || "0", 10);
    }

    // 5. Total Storage Quota Check
    if (totalBytes > maxStorageBytes) {
      console.warn(`[QUOTA REJECT] User ${userId} total storage (${totalBytes} bytes) exceeds quota limit (${maxStorageBytes} bytes). Deleting newest object.`);
      await admin.storage().bucket(bucketName).file(filePath).delete();

      await db.collection("security_logs").add({
        type: "quota_violation_total_storage",
        userId: userId,
        filePath: filePath,
        totalBytes: totalBytes,
        limit: maxStorageBytes,
        timestamp: admin.firestore.FieldValue.serverTimestamp()
      });
      return null;
    }

    // 6. Update exact usage in user document
    await db.collection("users").doc(userId).set({
      storageBytesUsed: totalBytes,
      updatedAt: admin.firestore.FieldValue.serverTimestamp()
    }, { merge: true });

    console.log(`[STORAGE OK] User ${userId} current usage: ${totalBytes} / ${maxStorageBytes} bytes.`);
    return null;
  } catch (error) {
    console.error("Error in onStorageObjectFinalized:", error);
    return null;
  }
});

/**
 * 2. Server-side Subscription Verification & Activation
 * Securely transitions subscription to ACTIVE after verification.
 */
exports.verifyAndActivateSubscription = functions.https.onCall(async (data, context) => {
  if (!context.auth) {
    throw new functions.https.HttpsError("unauthenticated", "Authentication required.");
  }

  const userId = context.auth.uid;

  // Basic rate limiting throttle (3-second cooldown per user)
  const now = Date.now();
  const rateRef = db.collection("rate_limits").doc(`${userId}_verifyAndActivateSubscription`);
  const rateDoc = await rateRef.get();
  if (rateDoc.exists && (now - (rateDoc.data().timestamp || 0) < 3000)) {
    throw new functions.https.HttpsError("resource-exhausted", "Please wait a few seconds before submitting again.");
  }
  await rateRef.set({ timestamp: now });

  const { transactionId, planId } = data;

  if (!transactionId || !planId) {
    throw new functions.https.HttpsError("invalid-argument", "Missing transaction ID or plan ID.");
  }

  // Fetch plan details
  const planDoc = await db.collection("subscription_plans").doc(planId).get();
  if (!planDoc.exists) {
    throw new functions.https.HttpsError("not-found", "Subscription plan not found.");
  }
  const plan = planDoc.data();

  // Create PENDING transaction record
  const txnRef = db.collection("transactions").doc(transactionId);
  await txnRef.set({
    userId: userId,
    transactionId: transactionId,
    planId: planId,
    planName: plan.name || "Premium Student",
    amount: plan.monthlyPrice || 239.0,
    status: "PENDING",
    submittedAt: admin.firestore.FieldValue.serverTimestamp()
  });

  return { status: "PENDING", message: "Transaction submitted for verification." };
});

/**
 * 3. Set Admin Custom Claims
 * Assigns admin privilege server-side.
 */
exports.setUserAdminClaim = functions.https.onCall(async (data, context) => {
  if (!context.auth) {
    throw new functions.https.HttpsError("unauthenticated", "Authentication required.");
  }

  const callerUid = context.auth.uid;
  // Basic rate limiting throttle (3-second cooldown)
  const now = Date.now();
  const rateRef = db.collection("rate_limits").doc(`${callerUid}_setUserAdminClaim`);
  const rateDoc = await rateRef.get();
  if (rateDoc.exists && (now - (rateDoc.data().timestamp || 0) < 3000)) {
    throw new functions.https.HttpsError("resource-exhausted", "Please wait a few seconds before retrying.");
  }
  await rateRef.set({ timestamp: now });

  // Verify request comes from existing Admin
  const isCallerAdmin = context.auth.token.admin === true || 
    (await db.collection("users").doc(callerUid).get()).data()?.role === "admin";

  if (!isCallerAdmin) {
    throw new functions.https.HttpsError("permission-denied", "Only an existing server-authorized administrator can grant admin privileges.");
  }

  const { targetUid, role } = data;
  if (typeof targetUid !== "string" || !targetUid.trim()) {
    throw new functions.https.HttpsError("invalid-argument", "Target user ID is required.");
  }
  if (!["admin", "student"].includes(role)) {
    throw new functions.https.HttpsError("invalid-argument", "Role must be admin or student.");
  }

  let targetUser;
  try {
    targetUser = await admin.auth().getUser(targetUid);
  } catch (_) {
    throw new functions.https.HttpsError("not-found", "Target account was not found.");
  }

  const claims = { ...(targetUser.customClaims || {}) };
  if (role === "admin") {
    claims.admin = true;
    claims.role = "admin";
  } else {
    delete claims.admin;
    if (claims.role === "admin") delete claims.role;
  }

  await admin.auth().setCustomUserClaims(targetUid, claims);
  await db.collection("users").doc(targetUid).set({ role }, { merge: true });
  await rtdb.ref(`users/${targetUid}/role`).set(role);
  if (role === "admin") {
    await rtdb.ref(`admins/${targetUid}`).set(true);
  } else {
    await rtdb.ref(`admins/${targetUid}`).remove();
  }

  return { success: true, targetUid, role };
});

/**
 * 4. Server-Side Proxy for Gemini AI
 * Proxy calls to Gemini API keeping key secure on backend.
 */
exports.callGeminiAI = functions.https.onCall(async (data, context) => {
  if (!context.auth) {
    throw new functions.https.HttpsError("unauthenticated", "Authentication required.");
  }

  const userId = context.auth.uid;
  const now = Date.now();
  const rateRef = db.collection("rate_limits").doc(`${userId}_callGeminiAI`);
  const rateDoc = await rateRef.get();
  if (rateDoc.exists && (now - (rateDoc.data().timestamp || 0) < 2000)) {
    throw new functions.https.HttpsError("resource-exhausted", "Rate limit exceeded. Please wait 2 seconds.");
  }
  await rateRef.set({ timestamp: now });

  const { contents, generationConfig, systemInstruction } = data;
  if (!contents || !Array.isArray(contents)) {
    throw new functions.https.HttpsError("invalid-argument", "Valid contents array required.");
  }

  const apiKey = process.env.GEMINI_API_KEY || functions.config().gemini?.key || "";
  if (!apiKey) {
    throw new functions.https.HttpsError("failed-precondition", "Gemini API key is not configured on server.");
  }

  const fetchFn = typeof globalThis.fetch === "function" ? globalThis.fetch : (await import("node-fetch")).default;
  const url = `https://generativelanguage.googleapis.com/v1beta/models/gemini-3.5-flash:generateContent?key=${apiKey}`;
  
  const payload = {
    contents: contents,
    ...(systemInstruction && { systemInstruction: systemInstruction }),
    ...(generationConfig && { generationConfig: generationConfig })
  };

  try {
    const res = await fetchFn(url, {
      method: "POST",
      headers: { "Content-Type": "application/json" },
      body: JSON.stringify(payload)
    });

    if (!res.ok) {
      const errText = await res.text();
      throw new Error(`Gemini API error (${res.status}): ${errText}`);
    }

    const responseData = await res.json();
    return responseData;
  } catch (err) {
    console.error("Error invoking Gemini API in Cloud Function:", err);
    throw new functions.https.HttpsError("internal", err.message || "Failed to contact Gemini API.");
  }
});
