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

  // Campus Flow has exactly one administrator: the verified owner account.
  const ownerEmail = String(process.env.CAMPUS_FLOW_OWNER_EMAIL || "").trim().toLowerCase();
  if (!ownerEmail) {
    throw new functions.https.HttpsError("failed-precondition", "Set CAMPUS_FLOW_OWNER_EMAIL in the Functions environment.");
  }
  const callerEmail = String(context.auth.token.email || "").trim().toLowerCase();
  const emailVerified = context.auth.token.email_verified === true;
  if (!emailVerified || callerEmail !== ownerEmail) {
    throw new functions.https.HttpsError("permission-denied", "Only the verified Campus Flow owner can manage the owner role.");
  }

  const { targetUid, role } = data || {};
  if (typeof targetUid !== "string" || targetUid !== context.auth.uid) {
    throw new functions.https.HttpsError("permission-denied", "Admin privileges can only belong to the authenticated owner account.");
  }
  if (!["admin", "student"].includes(role)) {
    throw new functions.https.HttpsError("invalid-argument", "Role must be admin or student.");
  }

  const owner = await admin.auth().getUser(context.auth.uid);
  if (!owner.email || owner.email.toLowerCase() !== ownerEmail) {
    throw new functions.https.HttpsError("permission-denied", "Authenticated account does not match the designated owner.");
  }

  const claims = { ...(owner.customClaims || {}) };
  if (role === "admin") {
    claims.admin = true;
    claims.role = "admin";
  } else {
    delete claims.admin;
    if (claims.role === "admin") delete claims.role;
  }

  await admin.auth().setCustomUserClaims(context.auth.uid, claims);
  await db.collection("users").doc(context.auth.uid).set({ role }, { merge: true });
  await rtdb.ref(`users/${context.auth.uid}/role`).set(role);
  if (role === "admin") {
    await rtdb.ref(`admins/${context.auth.uid}`).set(true);
  } else {
    await rtdb.ref(`admins/${context.auth.uid}`).remove();
  }

  return { success: true, targetUid: context.auth.uid, role };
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

  const allowedOwnerEmail = String(process.env.CAMPUS_FLOW_OWNER_EMAIL || "").trim().toLowerCase();
  if (!allowedOwnerEmail) {
    throw new functions.https.HttpsError("failed-precondition", "Set CAMPUS_FLOW_OWNER_EMAIL in the Functions environment.");
  }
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

  // Enforce the single-owner policy: remove any legacy admin claims from every other account.
  let pageToken;
  do {
    const page = await admin.auth().listUsers(1000, pageToken);
    for (const account of page.users) {
      if (account.uid === ownerUid) continue;
      const otherClaims = { ...(account.customClaims || {}) };
      const hadAdminClaim = otherClaims.admin === true || otherClaims.role === "admin";
      if (!hadAdminClaim) continue;
      delete otherClaims.admin;
      if (otherClaims.role === "admin") delete otherClaims.role;
      await admin.auth().setCustomUserClaims(account.uid, otherClaims);
      await db.collection("users").doc(account.uid).set({ role: "student" }, { merge: true });
      await rtdb.ref(`users/${account.uid}/role`).set("student");
      await rtdb.ref(`admins/${account.uid}`).remove();
    }
    pageToken = page.pageToken;
  } while (pageToken);

  return { success: true, role: "admin", email: allowedOwnerEmail, singleOwnerPolicy: true };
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
