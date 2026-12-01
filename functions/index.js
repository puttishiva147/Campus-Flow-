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
 * Razorpay subscription checkout.
 * Secrets are configured only in Firebase Functions runtime config:
 * razorpay.key_id, razorpay.key_secret, razorpay.webhook_secret.
 */
const crypto = require("crypto");

function razorpayConfig() {
  const cfg = functions.config().razorpay || {};
  const keyId = process.env.RAZORPAY_KEY_ID || cfg.key_id || "";
  const keySecret = process.env.RAZORPAY_KEY_SECRET || cfg.key_secret || "";
  const webhookSecret = process.env.RAZORPAY_WEBHOOK_SECRET || cfg.webhook_secret || "";
  return { keyId, keySecret, webhookSecret };
}

exports.createRazorpayPaymentLink = functions.runWith({ secrets: ["RAZORPAY_KEY_ID", "RAZORPAY_KEY_SECRET"] }).https.onCall(async (data, context) => {
  if (!context.auth) {
    throw new functions.https.HttpsError("unauthenticated", "Sign in before purchasing a plan.");
  }
  const { keyId, keySecret } = razorpayConfig();
  if (!keyId || !keySecret) {
    throw new functions.https.HttpsError("failed-precondition", "Razorpay is not configured on the server yet. No payment has been initiated.");
  }

  const planId = String(data.planId || "").trim();
  const billingCycle = String(data.billingCycle || "Monthly");
  if (!planId || !["Monthly", "Yearly", "Quarterly"].includes(billingCycle)) {
    throw new functions.https.HttpsError("invalid-argument", "Choose a valid plan and billing cycle.");
  }

  const planSnap = await rtdb.ref("subscription_plans/" + planId).get();
  // The first-run Room seed is local. Keep the published default Premium price available
  // server-side until an administrator saves the same plan to Realtime Database.
  const plan = planSnap.exists() ? (planSnap.val() || {}) :
    (planId === "premium_student" ? {
      name: "Premium Student",
      monthlyPrice: 239,
      yearlyPrice: 2390,
      currency: "INR",
      isActive: true,
      isHidden: false
    } : null);
  if (!plan) {
    throw new functions.https.HttpsError("not-found", "This subscription plan is not available on the server.");
  }
  if (plan.isActive === false || plan.isHidden === true) {
    throw new functions.https.HttpsError("failed-precondition", "This plan is currently unavailable.");
  }
  const price = billingCycle === "Yearly" ? Number(plan.yearlyPrice) :
    billingCycle === "Quarterly" ? Number(plan.quarterlyPrice || Number(plan.monthlyPrice) * 3) :
    Number(plan.monthlyPrice);
  if (!Number.isFinite(price) || price <= 0) {
    throw new functions.https.HttpsError("failed-precondition", "This plan has no valid payable price.");
  }

  const uid = context.auth.uid;
  const user = await admin.auth().getUser(uid);
  const amount = Math.round(price * 100);
  const receiptId = "cf_" + uid.slice(0, 8) + "_" + Date.now();
  const fetchFn = globalThis.fetch;
  if (typeof fetchFn !== "function") {
    throw new functions.https.HttpsError("unavailable", "Payment service is temporarily unavailable.");
  }

  const response = await fetchFn("https://api.razorpay.com/v1/payment_links", {
    method: "POST",
    headers: {
      "Authorization": "Basic " + Buffer.from(keyId + ":" + keySecret).toString("base64"),
      "Content-Type": "application/json"
    },
    body: JSON.stringify({
      amount,
      currency: "INR",
      accept_partial: false,
      reference_id: receiptId,
      description: "Campus Flow - " + String(plan.name || "Premium Student") + " (" + billingCycle + ")",
      customer: { email: user.email || undefined },
      notify: { sms: false, email: !!user.email },
      reminder_enable: false,
      notes: { userId: uid, planId, billingCycle, planName: String(plan.name || "Premium Student") }
    })
  });

  const body = await response.json();
  if (!response.ok || !body.id || !body.short_url) {
    console.error("Razorpay payment-link creation failed", body);
    throw new functions.https.HttpsError("internal", "Razorpay could not create the payment link. No subscription was activated.");
  }

  await db.collection("payment_orders").doc(body.id).create({
    userId: uid,
    email: user.email || "",
    planId,
    planName: String(plan.name || "Premium Student"),
    billingCycle,
    amount,
    currency: "INR",
    status: "PENDING",
    provider: "razorpay",
    paymentLinkId: body.id,
    shortUrl: body.short_url,
    createdAt: admin.firestore.FieldValue.serverTimestamp()
  });

  return { paymentLinkId: body.id, shortUrl: body.short_url, amount, currency: "INR" };
});

/**
 * Razorpay webhook is the authority for payment success.
 * Configure this URL in the Razorpay dashboard for payment_link.paid.
 */
exports.razorpaySubscriptionWebhook = functions.runWith({ secrets: ["RAZORPAY_WEBHOOK_SECRET"] }).https.onRequest(async (req, res) => {
  if (req.method !== "POST") return res.status(405).send("Method not allowed");
  const { webhookSecret } = razorpayConfig();
  if (!webhookSecret) return res.status(503).send("Webhook secret is not configured");

  const signature = req.get("x-razorpay-signature") || "";
  const rawBody = req.rawBody;
  if (!signature || !rawBody) return res.status(400).send("Missing webhook signature or body");

  const expected = crypto.createHmac("sha256", webhookSecret).update(rawBody).digest();
  let received;
  try { received = Buffer.from(signature, "hex"); } catch (_) { return res.status(400).send("Invalid signature"); }
  if (received.length !== expected.length || !crypto.timingSafeEqual(received, expected)) {
    return res.status(400).send("Invalid webhook signature");
  }

  const event = req.body && req.body.event;
  if (event !== "payment_link.paid") return res.status(200).send("Event ignored");

  try {
    const link = req.body.payload?.payment_link?.entity;
    const payment = req.body.payload?.payment?.entity;
    const linkId = link?.id;
    if (!linkId || link.status !== "paid") return res.status(200).send("Not paid");

    const orderRef = db.collection("payment_orders").doc(linkId);
    let activatedOrder = null;
    let activatedSubscription = null;
    await db.runTransaction(async (tx) => {
      const orderSnap = await tx.get(orderRef);
      if (!orderSnap.exists) throw new Error("Unknown payment link");
      const order = orderSnap.data();
      if (order.status === "ACTIVE") return;
      if (Number(link.amount_paid || payment?.amount || 0) !== Number(order.amount)) {
        throw new Error("Paid amount does not match order");
      }

      const now = Date.now();
      const durationMs = order.billingCycle === "Yearly" ? 365 * 86400000 :
        order.billingCycle === "Quarterly" ? 90 * 86400000 : 30 * 86400000;
      activatedSubscription = {
        userId: order.userId, planId: order.planId, planName: order.planName,
        status: "ACTIVE", billingCycle: order.billingCycle, startDate: now,
        expiryDate: now + durationMs, autoRenew: false, paymentMethod: "Razorpay",
        paymentLinkId: linkId, paymentId: payment?.id || ""
      };
      activatedOrder = order;
      tx.set(db.collection("user_subscriptions").doc(order.userId), {
        ...activatedSubscription,
        updatedAt: admin.firestore.FieldValue.serverTimestamp()
      }, { merge: true });
      tx.set(db.collection("invoices").doc("RZP-" + linkId), {
        invoiceId: "RZP-" + linkId,
        userId: order.userId,
        userEmail: order.email,
        planName: order.planName + " (" + order.billingCycle + ")",
        planId: order.planId,
        amount: order.amount / 100,
        currency: "₹",
        paymentMethod: "Razorpay",
        gatewayProvider: "Razorpay",
        transactionRef: payment?.id || linkId,
        status: "SUCCESS",
        timestamp: now
      });
      tx.update(orderRef, {
        status: "ACTIVE",
        paymentId: payment?.id || "",
        paidAt: admin.firestore.FieldValue.serverTimestamp()
      });
    });

    // Razorpay may retry webhooks. Never extend an already-activated subscription.
    if (!activatedOrder || !activatedSubscription) {
      return res.status(200).send("Payment was already processed");
    }
    const order = activatedOrder;
    const subscription = activatedSubscription;
    const emailKey = String(order.email || "").toLowerCase().replace(/\./g, "_");
    await rtdb.ref("user_subscriptions/" + order.userId).set(subscription);
    if (emailKey) await rtdb.ref("user_subscriptions/" + emailKey).set(subscription);
    await rtdb.ref("invoices/RZP-" + linkId).set({
      invoiceId: "RZP-" + linkId, userId: order.userId, userEmail: order.email,
      planId: order.planId, planName: order.planName + " (" + order.billingCycle + ")",
      amount: order.amount / 100, currency: "₹", paymentMethod: "Razorpay",
      gatewayProvider: "Razorpay", transactionRef: payment?.id || linkId,
      status: "SUCCESS", timestamp: now
    });
    return res.status(200).send("Payment verified and subscription activated");
  } catch (error) {
    console.error("Razorpay webhook processing failed", error);
    return res.status(500).send("Webhook processing failed");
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
