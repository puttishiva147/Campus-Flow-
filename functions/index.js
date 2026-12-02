const functions = require("firebase-functions");
const admin = require("firebase-admin");

admin.initializeApp();
const db = admin.firestore();
const rtdb = admin.database();

/**
 * 1. Storage Quota & File Size Enforcement
 * Triggered automatically on Firebase Storage file finalization.
 * Applies the same free storage allowance to every account.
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
    // Campus Flow is permanently free: apply one consistent storage allowance to every account.
    const maxStorageBytes = 10 * 1024 * 1024 * 1024; // 10GB
    const maxSingleFileBytes = 100 * 1024 * 1024; // 100MB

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
  const isCallerAdmin = context.auth.token.admin === true || context.auth.token.role === "admin";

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
 * One-time bootstrap for the designated Campus Flow owner account.
 * Requires Firebase Authentication and a verified matching email.
 * No password is stored or accepted by this function.
 */
exports.bootstrapCampusFlowOwner = functions.https.onCall(async (data, context) => {
  if (!context.auth) {
    throw new functions.https.HttpsError("unauthenticated", "Sign in first.");
  }

  const allowedOwnerEmail = "puttishiva147@gmail.com";
  const callerEmail = String(context.auth.token.email || "").trim().toLowerCase();
  const emailVerified = context.auth.token.email_verified === true;

  if (!emailVerified || callerEmail !== allowedOwnerEmail) {
    throw new functions.https.HttpsError("permission-denied", "Only the verified designated owner account can be bootstrapped.");
  }

  const ownerUid = context.auth.uid;
  const owner = await admin.auth().getUser(ownerUid);
  if (!owner.email || owner.email.toLowerCase() !== allowedOwnerEmail) {
    throw new functions.https.HttpsError("permission-denied", "Authenticated account does not match the owner email.");
  }

  const claims = { ...(owner.customClaims || {}), admin: true, role: "admin" };
  await admin.auth().setCustomUserClaims(ownerUid, claims);
  await db.collection("users").doc(ownerUid).set({ role: "admin" }, { merge: true });
  await rtdb.ref(`users/${ownerUid}/role`).set("admin");
  await rtdb.ref(`admins/${ownerUid}`).set(true);

  return { success: true, role: "admin", email: allowedOwnerEmail };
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
