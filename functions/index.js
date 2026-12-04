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


/** Campus Flow Institutional Network: privileged writes stay server-side. */
const crypto = require("crypto");

function requireInstitutionAuth(context) {
  if (!context.auth) throw new functions.https.HttpsError("unauthenticated", "Sign in to continue.");
  if (context.auth.token.email_verified !== true) throw new functions.https.HttpsError("failed-precondition", "Verify your email address first.");
  return context.auth;
}
async function getInstitutionMembership(institutionId, uid) {
  const snap = await db.collection("institutions").doc(institutionId).collection("members").doc(uid).get();
  return snap.exists && snap.data().status === "active" ? snap.data() : null;
}
async function requireInstitutionRole(institutionId, uid, roles) {
  const member = await getInstitutionMembership(institutionId, uid);
  if (!member || !roles.includes(member.role)) throw new functions.https.HttpsError("permission-denied", "Institutional permission denied.");
  return member;
}
function cleanInstitutionText(value, max) { return typeof value === "string" ? value.trim().slice(0, max) : ""; }

exports.getMyInstitutionMembership = functions.https.onCall(async (data, context) => {
  const auth = requireInstitutionAuth(context);
  const snapshot = await db.collectionGroup("members").where("uid", "==", auth.uid).where("status", "==", "active").get();
  const memberships = [];
  for (const memberDoc of snapshot.docs) {
    const institutionRef = memberDoc.ref.parent.parent;
    if (!institutionRef) continue;
    const institution = await institutionRef.get();
    if (!institution.exists || institution.data().status !== "active") continue;
    const member = memberDoc.data();
    memberships.push({
      institutionId: institutionRef.id,
      institutionName: institution.data().name || "Institution",
      institutionType: institution.data().institutionType || "college",
      uid: auth.uid,
      email: member.email || auth.token.email || "",
      role: member.role || "student",
      departmentId: member.departmentId || "",
      classId: member.classId || ""
    });
  }
  memberships.sort((a, b) => a.institutionName.localeCompare(b.institutionName));
  return { success: true, memberships, membership: memberships[0] || null };
});

exports.createInstitution = functions.https.onCall(async (data, context) => {
  const auth = requireInstitutionAuth(context);
  const name = cleanInstitutionText(data && data.name, 120);
  const type = cleanInstitutionText(data && data.institutionType, 40) || "college";
  if (name.length < 3 || !["college", "university", "school", "institute", "tutorial"].includes(type))
    throw new functions.https.HttpsError("invalid-argument", "Provide a valid institution name and type.");
  const ref = db.collection("institutions").doc();
  const code = crypto.randomBytes(5).toString("hex").toUpperCase();
  const now = admin.firestore.FieldValue.serverTimestamp();
  const batch = db.batch();
  batch.set(ref, { name, institutionType: type, institutionCode: code, createdBy: auth.uid, status: "active", createdAt: now, updatedAt: now });
  batch.set(ref.collection("members").doc(auth.uid), {
    uid: auth.uid, email: String(auth.token.email || "").toLowerCase(),
    displayName: cleanInstitutionText(auth.token.name, 100), role: "institution_admin",
    departmentId: null, status: "active", joinedAt: now
  });
  await batch.commit();
  return { success: true, institutionId: ref.id, institutionCode: code };
});

exports.createInstitutionDepartment = functions.https.onCall(async (data, context) => {
  const auth = requireInstitutionAuth(context);
  const institutionId = cleanInstitutionText(data && data.institutionId, 128);
  const name = cleanInstitutionText(data && data.name, 100);
  const shortCode = cleanInstitutionText(data && data.shortCode, 20).toUpperCase();
  if (!institutionId || name.length < 2) throw new functions.https.HttpsError("invalid-argument", "Institution and department name are required.");
  await requireInstitutionRole(institutionId, auth.uid, ["institution_admin"]);
  const ref = db.collection("institutions").doc(institutionId).collection("departments").doc();
  await ref.set({ name, shortCode, status: "active", createdBy: auth.uid, createdAt: admin.firestore.FieldValue.serverTimestamp(), updatedAt: admin.firestore.FieldValue.serverTimestamp() });
  return { success: true, departmentId: ref.id };
});

exports.createInstitutionClass = functions.https.onCall(async (data, context) => {
  const auth = requireInstitutionAuth(context);
  const institutionId = cleanInstitutionText(data && data.institutionId, 128);
  const departmentId = cleanInstitutionText(data && data.departmentId, 128);
  const name = cleanInstitutionText(data && data.name, 100);
  const section = cleanInstitutionText(data && data.section, 40);
  if (!institutionId || !departmentId || name.length < 2) throw new functions.https.HttpsError("invalid-argument", "Institution, department and class name are required.");
  const caller = await requireInstitutionRole(institutionId, auth.uid, ["institution_admin", "hod"]);
  if (caller.role === "hod" && caller.departmentId !== departmentId) throw new functions.https.HttpsError("permission-denied", "HODs can create classes only in their own department.");
  const dept = await db.collection("institutions").doc(institutionId).collection("departments").doc(departmentId).get();
  if (!dept.exists || dept.data().status !== "active") throw new functions.https.HttpsError("not-found", "Active department not found.");
  const ref = db.collection("institutions").doc(institutionId).collection("classes").doc();
  await ref.set({ name, section, departmentId, status: "active", createdBy: auth.uid, createdAt: admin.firestore.FieldValue.serverTimestamp(), updatedAt: admin.firestore.FieldValue.serverTimestamp() });
  return { success: true, classId: ref.id };
});

exports.onInstitutionAnnouncementCreated = functions.firestore
  .document("institutions/{institutionId}/announcements/{announcementId}")
  .onCreate(async (snapshot, context) => {
    const { institutionId, announcementId } = context.params;
    const update = snapshot.data() || {};
    const institutionRef = db.collection("institutions").doc(institutionId);
    let membersQuery = institutionRef.collection("members").where("status", "==", "active");
    if (update.classId) membersQuery = membersQuery.where("classId", "==", update.classId);
    else if (update.departmentId) membersQuery = membersQuery.where("departmentId", "==", update.departmentId);
    const members = await membersQuery.get();
    const tokens = [];
    for (const member of members.docs) {
      if (member.id === update.authorUid) continue;
      const devices = await member.ref.collection("devices").get();
      devices.docs.forEach(device => {
        const token = device.get("token");
        if (typeof token === "string" && token.length > 20) tokens.push({ ref: device.ref, token });
      });
    }
    if (!tokens.length) return null;
    const title = String(update.title || (update.type === "event" ? "Campus event" : "Campus notice")).slice(0, 80);
    const body = String(update.body || "A new campus update is available.").slice(0, 300);
    for (let i = 0; i < tokens.length; i += 500) {
      const batch = tokens.slice(i, i + 500);
      const result = await admin.messaging().sendEachForMulticast({
        tokens: batch.map(item => item.token),
        notification: { title, body },
        data: { type: "institution_update", institutionId, announcementId }
      });
      const removals = [];
      result.responses.forEach((response, index) => {
        if (!response.success) {
          const code = response.error && response.error.code;
          if (code === "messaging/registration-token-not-registered" || code === "messaging/invalid-registration-token") removals.push(batch[index].ref.delete());
        }
      });
      if (removals.length) await Promise.all(removals);
    }
    console.log("Institution update notifications sent", { institutionId, announcementId, recipients: tokens.length });
    return null;
  });

exports.createInstitutionInvite = functions.https.onCall(async (data, context) => {
  const auth = requireInstitutionAuth(context);
  const institutionId = cleanInstitutionText(data && data.institutionId, 128);
  const departmentId = cleanInstitutionText(data && data.departmentId, 128);
  const classId = cleanInstitutionText(data && data.classId, 128);
  const email = cleanInstitutionText(data && data.email, 254).toLowerCase();
  const role = cleanInstitutionText(data && data.role, 30);
  if (!institutionId || !email.includes("@") || !["institution_admin", "hod", "department_admin", "faculty", "class_teacher", "student"].includes(role))
    throw new functions.https.HttpsError("invalid-argument", "Provide a valid email, institution and role.");
  const caller = await getInstitutionMembership(institutionId, auth.uid);
  if (!caller) throw new functions.https.HttpsError("permission-denied", "Institution membership required.");
  const isAdmin = caller.role === "institution_admin";
  const isOwnHodDepartment = caller.role === "hod" && caller.departmentId === departmentId;
  if ((role === "institution_admin" || role === "hod" || role === "department_admin") && !isAdmin)
    throw new functions.https.HttpsError("permission-denied", "Only the institution admin can assign administrative roles.");
  if (!isAdmin && !(isOwnHodDepartment && ["faculty", "class_teacher", "student"].includes(role)))
    throw new functions.https.HttpsError("permission-denied", "HODs may invite faculty, class teachers, and students only to their own department.");
  if (role !== "institution_admin" && !departmentId) throw new functions.https.HttpsError("invalid-argument", "Select a department for this role.");
  if (departmentId) {
    const dept = await db.collection("institutions").doc(institutionId).collection("departments").doc(departmentId).get();
    if (!dept.exists || dept.data().status !== "active") throw new functions.https.HttpsError("not-found", "Active department not found.");
  }
  if (["class_teacher", "student"].includes(role) && !classId) throw new functions.https.HttpsError("invalid-argument", "Select a class for this class teacher or student.");
  if (classId) {
    if (!departmentId) throw new functions.https.HttpsError("invalid-argument", "A class assignment requires a department.");
    const classSnap = await db.collection("institutions").doc(institutionId).collection("classes").doc(classId).get();
    if (!classSnap.exists || classSnap.data().status !== "active" || classSnap.data().departmentId !== departmentId)
      throw new functions.https.HttpsError("not-found", "Active class not found in the selected department.");
  }
  const rawToken = crypto.randomBytes(24).toString("hex");
  const tokenHash = crypto.createHash("sha256").update(rawToken).digest("hex");
  const expiresAt = admin.firestore.Timestamp.fromMillis(Date.now() + 7 * 24 * 60 * 60 * 1000);
  await db.collection("institution_invites").doc(tokenHash).set({
    institutionId, departmentId: departmentId || null, classId: classId || null, email, role, createdBy: auth.uid,
    status: "pending", expiresAt, createdAt: admin.firestore.FieldValue.serverTimestamp()
  });
  return { success: true, inviteToken: rawToken, expiresAt: expiresAt.toDate().toISOString() };
});

exports.acceptInstitutionInvite = functions.https.onCall(async (data, context) => {
  const auth = requireInstitutionAuth(context);
  const token = cleanInstitutionText(data && data.inviteToken, 128);
  if (!/^[a-f0-9]{48}$/i.test(token)) throw new functions.https.HttpsError("invalid-argument", "Invalid invitation token.");
  const hash = crypto.createHash("sha256").update(token).digest("hex");
  const inviteRef = db.collection("institution_invites").doc(hash);
  await db.runTransaction(async tx => {
    const inviteSnap = await tx.get(inviteRef);
    if (!inviteSnap.exists) throw new functions.https.HttpsError("not-found", "Invitation not found.");
    const invite = inviteSnap.data();
    if (invite.status !== "pending" || !invite.expiresAt || invite.expiresAt.toMillis() < Date.now())
      throw new functions.https.HttpsError("failed-precondition", "Invitation is expired or already used.");
    const email = String(auth.token.email || "").toLowerCase();
    if (email !== invite.email) throw new functions.https.HttpsError("permission-denied", "Sign in with the email address that received this invitation.");
    const institutionRef = db.collection("institutions").doc(invite.institutionId);
    const institution = await tx.get(institutionRef);
    if (!institution.exists || institution.data().status !== "active") throw new functions.https.HttpsError("not-found", "Institution is not active.");
    const memberRef = institutionRef.collection("members").doc(auth.uid);
    const existing = await tx.get(memberRef);
    if (existing.exists && existing.data().status === "active") throw new functions.https.HttpsError("already-exists", "You already belong to this institution.");
    tx.set(memberRef, { uid: auth.uid, email, displayName: cleanInstitutionText(auth.token.name, 100), role: invite.role, departmentId: invite.departmentId || null, classId: invite.classId || null, status: "active", joinedAt: admin.firestore.FieldValue.serverTimestamp() });
    tx.update(inviteRef, { status: "accepted", acceptedBy: auth.uid, acceptedAt: admin.firestore.FieldValue.serverTimestamp() });
  });
  const accepted = (await inviteRef.get()).data();
  return { success: true, institutionId: accepted.institutionId, departmentId: accepted.departmentId || null, classId: accepted.classId || null, role: accepted.role };
});

exports.registerInstitutionFcmToken = functions.https.onCall(async (data, context) => {
  const auth = requireInstitutionAuth(context);
  const institutionId = cleanInstitutionText(data && data.institutionId, 128);
  const token = cleanInstitutionText(data && data.token, 4096);
  if (!institutionId || token.length < 20) throw new functions.https.HttpsError("invalid-argument", "A valid institution and device token are required.");
  const member = await getInstitutionMembership(institutionId, auth.uid);
  if (!member) throw new functions.https.HttpsError("permission-denied", "Active institution membership required.");
  const tokenId = crypto.createHash("sha256").update(token).digest("hex");
  await db.collection("institutions").doc(institutionId).collection("members").doc(auth.uid)
    .collection("devices").doc(tokenId).set({
      token, platform: "android", updatedAt: admin.firestore.FieldValue.serverTimestamp()
    }, { merge: true });
  return { success: true };
});

exports.onInstitutionMessageCreated = functions.firestore
  .document("institutions/{institutionId}/channels/{channelId}/messages/{messageId}")
  .onCreate(async (snapshot, context) => {
    const { institutionId, channelId } = context.params;
    const message = snapshot.data() || {};
    const channelSnap = await db.collection("institutions").doc(institutionId).collection("channels").doc(channelId).get();
    if (!channelSnap.exists) return null;
    const channel = channelSnap.data() || {};
    let membersQuery = db.collection("institutions").doc(institutionId).collection("members").where("status", "==", "active");
    if (channel.classId) membersQuery = membersQuery.where("classId", "==", channel.classId);
    else if (channel.departmentId) membersQuery = membersQuery.where("departmentId", "==", channel.departmentId);
    const members = await membersQuery.get();
    const tokenRefs = [];
    for (const member of members.docs) {
      if (member.id === message.authorUid) continue;
      const devices = await member.ref.collection("devices").get();
      devices.docs.forEach(device => {
        const token = device.get("token");
        if (typeof token === "string" && token.length > 20) tokenRefs.push({ ref: device.ref, token });
      });
    }
    if (!tokenRefs.length) return null;
    const body = String(message.text || message.body || "You have a new campus message.").slice(0, 300);
    const title = String(channel.name || channel.title || "Campus Flow message").slice(0, 80);
    let failures = 0;
    for (let i = 0; i < tokenRefs.length; i += 500) {
      const batch = tokenRefs.slice(i, i + 500);
      const result = await admin.messaging().sendEachForMulticast({
        tokens: batch.map(item => item.token),
        notification: { title, body },
        data: { type: "institution_message", institutionId, channelId, messageId: context.params.messageId }
      });
      const removals = [];
      result.responses.forEach((response, index) => {
        if (!response.success) {
          failures += 1;
          const code = response.error && response.error.code;
          if (code === "messaging/registration-token-not-registered" || code === "messaging/invalid-registration-token") {
            removals.push(batch[index].ref.delete());
          }
        }
      });
      if (removals.length) await Promise.all(removals);
    }
    console.log("Institution message notifications sent", { institutionId, channelId, failures, recipients: tokenRefs.length });
    return null;
  });


exports.createInstitutionChannel = functions.https.onCall(async (data, context) => {
  const auth = requireInstitutionAuth(context);
  const institutionId = cleanInstitutionText(data && data.institutionId, 128);
  const name = cleanInstitutionText(data && data.name, 100);
  const departmentId = cleanInstitutionText(data && data.departmentId, 128);
  const classId = cleanInstitutionText(data && data.classId, 128);
  if (!institutionId || name.length < 2) throw new functions.https.HttpsError("invalid-argument", "Institution and channel name are required.");
  const caller = await getInstitutionMembership(institutionId, auth.uid);
  if (!caller) throw new functions.https.HttpsError("permission-denied", "Active institution membership required.");
  const isInstitutionAdmin = caller.role === "institution_admin";
  const departmentManager = ["hod", "department_admin", "faculty"].includes(caller.role) && departmentId && caller.departmentId === departmentId;
  const classTeacher = caller.role === "class_teacher" && classId && caller.classId === classId && caller.departmentId === departmentId;
  if (!isInstitutionAdmin && !departmentManager && !classTeacher) throw new functions.https.HttpsError("permission-denied", "You cannot create a channel outside your assigned scope.");
  if (departmentId) {
    const dept = await db.collection("institutions").doc(institutionId).collection("departments").doc(departmentId).get();
    if (!dept.exists || dept.data().status !== "active") throw new functions.https.HttpsError("not-found", "Active department not found.");
  } else if (!isInstitutionAdmin) {
    throw new functions.https.HttpsError("invalid-argument", "Select a department for this channel.");
  }
  if (classId) {
    if (!departmentId) throw new functions.https.HttpsError("invalid-argument", "A class channel requires a department.");
    const klass = await db.collection("institutions").doc(institutionId).collection("classes").doc(classId).get();
    if (!klass.exists || klass.data().status !== "active" || klass.data().departmentId !== departmentId)
      throw new functions.https.HttpsError("not-found", "Active class not found in the selected department.");
  }
  const ref = db.collection("institutions").doc(institutionId).collection("channels").doc();
  await ref.set({
    name, title: name, departmentId: departmentId || null, classId: classId || null,
    createdBy: auth.uid, status: "active",
    createdAt: admin.firestore.FieldValue.serverTimestamp(),
    updatedAt: admin.firestore.FieldValue.serverTimestamp()
  });
  return { success: true, channelId: ref.id };
});

