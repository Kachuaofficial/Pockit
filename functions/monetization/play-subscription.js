"use strict";

const crypto = require("node:crypto");
const {GoogleAuth} = require("google-auth-library");
const {FieldValue} = require("firebase-admin/firestore");
const P = require("./policy");

const PACKAGE_NAME = "com.invatech.pockit";
const PRODUCT_ID = "subs";
const API_ROOT = "https://androidpublisher.googleapis.com/androidpublisher/v3/applications";
const auth = new GoogleAuth({scopes:["https://www.googleapis.com/auth/androidpublisher"]});

function tokenKey(token) {
  return crypto.createHash("sha256").update(token).digest("hex");
}

function parseEntitlement(subscription, now = Date.now()) {
  const lineItems = (subscription.lineItems || []).filter(item => item.productId === PRODUCT_ID);
  const expiresAtMillis = lineItems.reduce((max, item) => {
    const parsed = Date.parse(item.expiryTime || "");
    return Number.isFinite(parsed) ? Math.max(max, parsed) : max;
  }, 0);
  const state = subscription.subscriptionState || "UNKNOWN";
  const stateAllowsAccess = [
    "SUBSCRIPTION_STATE_ACTIVE",
    "SUBSCRIPTION_STATE_IN_GRACE_PERIOD",
    "SUBSCRIPTION_STATE_CANCELED"
  ].includes(state);
  return {
    productValid: lineItems.length > 0,
    isPro: lineItems.length > 0 && stateAllowsAccess && expiresAtMillis > now,
    state,
    expiresAtMillis,
    basePlanId: lineItems.find(item => item.productId === PRODUCT_ID)?.offerDetails?.basePlanId || null,
    acknowledgementState: subscription.acknowledgementState || "UNKNOWN"
  };
}

function obfuscatedAccountId(uid) {
  return crypto.createHash("sha256").update(uid).digest("hex");
}

function createPlaySubscriptionService(db) {
  const tokens = db.collection("playSubscriptions");
  const entitlements = db.collection("proEntitlements");

  async function fetchSubscription(purchaseToken) {
    const client = await auth.getClient();
    const response = await client.request({
      url: `${API_ROOT}/${PACKAGE_NAME}/purchases/subscriptionsv2/tokens/${encodeURIComponent(purchaseToken)}`,
      method: "GET"
    });
    return response.data;
  }

  async function acknowledge(purchaseToken) {
    const client = await auth.getClient();
    await client.request({
      url: `${API_ROOT}/${PACKAGE_NAME}/purchases/subscriptions/${PRODUCT_ID}/tokens/${encodeURIComponent(purchaseToken)}:acknowledge`,
      method: "POST",
      data: {developerPayload:"pockit_pro_server_verified"}
    });
  }

  async function storeVerified(uid, purchaseToken, subscription, entitlement) {
    const tokenId = tokenKey(purchaseToken);
    const ref = tokens.doc(tokenId);
    await db.runTransaction(async transaction => {
      const old = await transaction.get(ref);
      if (old.exists && old.data().ownerUid !== uid) {
        P.fail("permission-denied", "This Google Play purchase is linked to another Pockit account.");
      }
      transaction.set(ref, {
        ownerUid: uid,
        productId: PRODUCT_ID,
        purchaseToken,
        subscriptionState: entitlement.state,
        expiryTimeMillis: entitlement.expiresAtMillis,
        basePlanId: entitlement.basePlanId,
        updatedAt: FieldValue.serverTimestamp()
      }, {merge:true});
    });
    await entitlements.doc(uid).set({
      productId: PRODUCT_ID,
      isPro: entitlement.isPro,
      subscriptionState: entitlement.state,
      expiryTimeMillis: entitlement.expiresAtMillis,
      updatedAt: FieldValue.serverTimestamp()
    }, {merge:true});
    return entitlement;
  }

  async function verifyOne(uid, purchaseToken) {
    const subscription = await fetchSubscription(purchaseToken);
    const entitlement = parseEntitlement(subscription);
    if (!entitlement.productValid) {
      P.fail("permission-denied", "The Google Play purchase doesn't include Pockit Pro.");
    }
    const linkedAccount = subscription.externalAccountIdentifiers?.obfuscatedExternalAccountId;
    if (linkedAccount && linkedAccount !== obfuscatedAccountId(uid)) {
      P.fail("permission-denied", "This Google Play purchase is linked to a different Pockit account.");
    }
    await storeVerified(uid, purchaseToken, subscription, entitlement);
    if (entitlement.isPro && entitlement.acknowledgementState === "ACKNOWLEDGEMENT_STATE_PENDING") {
      try { await acknowledge(purchaseToken); }
      catch (error) { console.warn("Pockit Pro acknowledgement failed", error.code || error.message); }
    }
    return entitlement;
  }

  async function sync(uid, data) {
    const purchaseToken = typeof data.purchaseToken === "string" ? data.purchaseToken.trim() : "";
    if (purchaseToken) {
      if (purchaseToken.length < 20 || purchaseToken.length > 4096) {
        P.fail("invalid-argument", "Invalid Google Play purchase token.");
      }
      const entitlement = await verifyOne(uid, purchaseToken);
      return {isPro:entitlement.isPro, expiresAtMillis:entitlement.expiresAtMillis};
    }

    const existing = await tokens.where("ownerUid", "==", uid).get();
    let best = {isPro:false, expiresAtMillis:0};
    for (const doc of existing.docs) {
      const token = doc.data().purchaseToken;
      if (typeof token !== "string" || !token) continue;
      try {
        const verified = await verifyOne(uid, token);
        if (verified.isPro && verified.expiresAtMillis > best.expiresAtMillis) {
          best = {isPro:true, expiresAtMillis:verified.expiresAtMillis};
        }
      } catch (error) {
        if (error instanceof P.CommerceError) throw error;
        console.warn("Pockit Pro sync failed for stored purchase", error.code || error.message);
      }
    }
    await entitlements.doc(uid).set({
      productId:PRODUCT_ID,
      isPro:best.isPro,
      expiryTimeMillis:best.expiresAtMillis,
      updatedAt:FieldValue.serverTimestamp()
    }, {merge:true});
    return best;
  }

  return {sync};
}

module.exports = {createPlaySubscriptionService, parseEntitlement};
