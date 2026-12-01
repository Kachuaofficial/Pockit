"use strict";

const {onCall, HttpsError} = require("firebase-functions/v2/https");
const {onDocumentCreated, onDocumentUpdated} = require("firebase-functions/v2/firestore");
const {getFirestore, FieldValue} = require("firebase-admin/firestore");
const {getMessaging} = require("firebase-admin/messaging");
const crypto = require("node:crypto");
const {dayDistance, unlockedAchievements} = require("./gamification-policy");

const db = getFirestore();
const REGION = "asia-south2";
const REMINDER_COST = 100;
const AD_COIN_REWARD = 200;
const MAX_AD_REWARDS_PER_DAY = 5;
const REMINDER_COOLDOWN_MS = 6 * 60 * 60 * 1000;

const REMINDER_TEMPLATES = Object.freeze({
  POLITE: (name, amount) => `${name}, a friendly Pockit reminder: ₹${amount} is still pending. Settle whenever convenient.`,
  NUDGE: (name, amount) => `${name}, your ₹${amount} has been missing its way home 😅 Time to settle?`,
  GUILT_TRIP: (name, amount) => `${name}, Pockit remembers the ₹${amount} even if you conveniently forgot 👀`,
  DRAMATIC: (name, amount) => `${name}, this ₹${amount} pending balance has had a longer journey than expected 🎭`,
});

const REWARDS = Object.freeze({
  EXPENSE_LOGGED: {xp: 10, coins: 2, dailyCap: 5, mission: "LOG_EXPENSE", missionXp: 50, missionCoins: 10},
  GOAL_CONTRIBUTION: {xp: 15, coins: 3, dailyCap: 3, mission: "SAVE_TOWARD_GOAL", missionXp: 100, missionCoins: 20},
  MONEY_CHECK_IN: {xp: 5, coins: 1, dailyCap: 1, mission: "MONEY_CHECK_IN", missionXp: 25, missionCoins: 5},
});

function dayKey(date = new Date()) {
  const parts = new Intl.DateTimeFormat("en-CA", {
    timeZone: "Asia/Kolkata", year: "numeric", month: "2-digit", day: "2-digit",
  }).formatToParts(date);
  const value = Object.fromEntries(parts.map((part) => [part.type, part.value]));
  return `${value.year}-${value.month}-${value.day}`;
}

async function ensureProfile(uid) {
  const ref = db.doc(`users/${uid}/gamification/profile`);
  await db.runTransaction(async (tx) => {
    const snap = await tx.get(ref);
    const today = dayKey();
    if (snap.exists) {
      if (snap.get("currentDay") !== today) {
        tx.set(ref, {currentDay: today, completedMissionIds: [], dailyActionCounts: {}, updatedAt: FieldValue.serverTimestamp()}, {merge: true});
      }
      return;
    }
    tx.create(ref, {
      xp: 0, coins: 0, currentStreak: 0, transactionCount: 0,
      goalContributionCount: 0, lastActiveDay: null, currentDay: today,
      completedMissionIds: [], dailyActionCounts: {}, unlockedAchievements: [], createdAt: FieldValue.serverTimestamp(),
      updatedAt: FieldValue.serverTimestamp(),
    });
  });
}

async function award(uid, eventId, action) {
  const reward = REWARDS[action];
  if (!reward) throw new Error(`Unknown gamification action: ${action}`);
  const profileRef = db.doc(`users/${uid}/gamification/profile`);
  const eventRef = db.doc(`users/${uid}/gamificationEvents/${eventId}`);
  const today = dayKey();

  return db.runTransaction(async (tx) => {
    const [eventSnap, profileSnap] = await Promise.all([tx.get(eventRef), tx.get(profileRef)]);
    if (eventSnap.exists) return {duplicate: true};

    const profile = profileSnap.data() || {};
    const isNewDay = profile.currentDay !== today;
    const completed = new Set(isNewDay ? [] : (profile.completedMissionIds || []));
    const counts = isNewDay ? {} : {...(profile.dailyActionCounts || {})};
    const previousActionCount = Number(counts[action] || 0);
    const earnsBaseReward = previousActionCount < reward.dailyCap;
    counts[action] = previousActionCount + 1;
    const firstMissionCompletion = !completed.has(reward.mission);
    if (firstMissionCompletion) completed.add(reward.mission);

    const previousXp = Number(profile.xp || 0);
    const xp = previousXp + (earnsBaseReward ? reward.xp : 0) + (firstMissionCompletion ? reward.missionXp : 0);
    const coins = Number(profile.coins || 0) + (earnsBaseReward ? reward.coins : 0) + (firstMissionCompletion ? reward.missionCoins : 0);
    const transactionCount = Number(profile.transactionCount || 0) + (action === "EXPENSE_LOGGED" ? 1 : 0);
    const goalContributionCount = Number(profile.goalContributionCount || 0) + (action === "GOAL_CONTRIBUTION" ? 1 : 0);
    const lastActiveDay = profile.lastActiveDay || null;
    const distance = dayDistance(lastActiveDay, today);
    const currentStreak = distance === 0 ? Number(profile.currentStreak || 1) :
      distance === 1 ? Number(profile.currentStreak || 0) + 1 : 1;
    const achievements = unlockedAchievements({transactionCount, goalContributionCount, streak: currentStreak, xp});

    tx.set(profileRef, {
      xp, coins, currentStreak, transactionCount, goalContributionCount,
      lastActiveDay: today, currentDay: today,
      completedMissionIds: [...completed], dailyActionCounts: counts, unlockedAchievements: achievements,
      updatedAt: FieldValue.serverTimestamp(),
    }, {merge: true});
    tx.create(eventRef, {action, day: today, xpAwarded: xp - previousXp, createdAt: FieldValue.serverTimestamp()});
    return {duplicate: false, xp, coins, currentStreak, completedMissionIds: [...completed]};
  });
}

exports.ensureGamificationProfile = onCall(
  // Authentication remains mandatory below. App Check is deliberately non-blocking here so
  // internal/debug installs can initialize rewards; all writes are server-calculated.
  {region: REGION, enforceAppCheck: false, maxInstances: 20},
  async (request) => {
    if (!request.auth) throw new HttpsError("unauthenticated", "Please sign in again.");
    await ensureProfile(request.auth.uid);
    return {ok: true};
  },
);

exports.completeMoneyCheckIn = onCall(
  // The daily event ID makes this idempotent, while Firebase Auth binds it to one user.
  {region: REGION, enforceAppCheck: false, maxInstances: 20},
  async (request) => {
    if (!request.auth) throw new HttpsError("unauthenticated", "Please sign in again.");
    const today = dayKey();
    return award(request.auth.uid, `checkin_${today}`, "MONEY_CHECK_IN");
  },
);

/** One server-decided spin per calendar day. The weighted result cannot be changed by the app. */
exports.spinCoinWheel = onCall(
  {region: REGION, enforceAppCheck: false, maxInstances: 20},
  async (request) => {
    if (!request.auth) throw new HttpsError("unauthenticated", "Please sign in again.");
    const uid = request.auth.uid;
    await ensureProfile(uid);
    const today = dayKey();
    const profileRef = db.doc(`users/${uid}/gamification/profile`);
    const eventRef = db.doc(`users/${uid}/gamificationEvents/spin_${today}`);
    // Weighted toward smaller prizes; the 200-coin jackpot remains intentionally rare.
    const roll = crypto.randomInt(100);
    const reward = roll < 40 ? 20 : roll < 68 ? 35 : roll < 86 ? 50 : roll < 96 ? 100 : 200;
    return db.runTransaction(async (tx) => {
      const [event, profile] = await Promise.all([tx.get(eventRef), tx.get(profileRef)]);
      if (event.exists) throw new HttpsError("already-exists", "Come back tomorrow for another spin.");
      const next = Number(profile.get("coins") || 0) + reward;
      tx.set(profileRef, {coins: next, updatedAt: FieldValue.serverTimestamp()}, {merge: true});
      tx.create(eventRef, {action: "COIN_WHEEL", coinsAwarded: reward, day: today, createdAt: FieldValue.serverTimestamp()});
      return {reward, coins: next, nextSpinDay: today};
    });
  },
);

/** Creates a short-lived, single-use receipt before a rewarded coin ad is shown. */
exports.beginRewardedCoinSession = onCall(
  {region: REGION, enforceAppCheck: false, maxInstances: 20},
  async (request) => {
    if (!request.auth) throw new HttpsError("unauthenticated", "Please sign in again.");
    const sessionId = crypto.randomUUID();
    await db.doc(`coinRewardSessions/${sessionId}`).create({
      uid: request.auth.uid,
      placement: "POCKIT_COINS_200",
      status: "OPEN",
      createdAtMillis: Date.now(),
      expiresAtMillis: Date.now() + 20 * 60 * 1000,
      createdAt: FieldValue.serverTimestamp(),
    });
    return {sessionId};
  },
);

/**
 * Grants the client callback reward once. Coins have no cash value and are daily capped. For
 * stronger fraud resistance, configure the same session ID as AdMob SSV custom_data in production.
 */
exports.claimRewardedCoinSession = onCall(
  {region: REGION, enforceAppCheck: false, maxInstances: 20},
  async (request) => {
    if (!request.auth) throw new HttpsError("unauthenticated", "Please sign in again.");
    const uid = request.auth.uid;
    const sessionId = String(request.data?.sessionId || "");
    if (!/^[0-9a-f-]{36}$/.test(sessionId)) throw new HttpsError("invalid-argument", "Invalid reward session.");
    await ensureProfile(uid);
    const today = dayKey();
    const sessionRef = db.doc(`coinRewardSessions/${sessionId}`);
    const profileRef = db.doc(`users/${uid}/gamification/profile`);
    const dayRef = db.doc(`users/${uid}/gamificationEvents/ad_day_${today}`);
    return db.runTransaction(async (tx) => {
      const [session, profile, day] = await Promise.all([tx.get(sessionRef), tx.get(profileRef), tx.get(dayRef)]);
      if (!session.exists || session.get("uid") !== uid || session.get("status") !== "OPEN") {
        throw new HttpsError("failed-precondition", "This reward was already used or is invalid.");
      }
      if (Number(session.get("expiresAtMillis") || 0) < Date.now()) throw new HttpsError("deadline-exceeded", "Reward session expired.");
      const count = Number(day.get("count") || 0);
      if (count >= MAX_AD_REWARDS_PER_DAY) throw new HttpsError("resource-exhausted", "Today's ad reward limit is complete.");
      const next = Number(profile.get("coins") || 0) + AD_COIN_REWARD;
      tx.update(sessionRef, {status: "CLAIMED", claimedAt: FieldValue.serverTimestamp()});
      tx.set(dayRef, {action: "REWARDED_AD", count: count + 1, day: today, updatedAt: FieldValue.serverTimestamp()}, {merge: true});
      tx.set(profileRef, {coins: next, updatedAt: FieldValue.serverTimestamp()}, {merge: true});
      return {reward: AD_COIN_REWARD, coins: next, remainingToday: MAX_AD_REWARDS_PER_DAY - count - 1};
    });
  },
);

/** Charges 100 coins and sends one consent-safe reminder to a connected Pockit friend. */
exports.sendPaymentReminder = onCall(
  {region: REGION, enforceAppCheck: false, maxInstances: 20},
  async (request) => {
    if (!request.auth) throw new HttpsError("unauthenticated", "Please sign in again.");
    const uid = request.auth.uid;
    const friendId = String(request.data?.friendId || "");
    const templateId = String(request.data?.templateId || "POLITE");
    const amountPaise = Number(request.data?.amountPaise || 0);
    if (!friendId || friendId === uid || !REMINDER_TEMPLATES[templateId] || !Number.isSafeInteger(amountPaise) || amountPaise <= 0) {
      throw new HttpsError("invalid-argument", "Choose a valid friend, amount and message.");
    }
    const friendshipId = uid < friendId ? `${uid}_${friendId}` : `${friendId}_${uid}`;
    const friendship = await db.doc(`friendships/${friendshipId}`).get();
    if (!friendship.exists || !(friendship.get("users") || []).includes(uid) || !(friendship.get("users") || []).includes(friendId)) {
      throw new HttpsError("permission-denied", "Payment reminders are only available for connected friends.");
    }
    await ensureProfile(uid);
    const profileRef = db.doc(`users/${uid}/gamification/profile`);
    const cooldownRef = db.doc(`commerceRateLimits/${uid}_reminder_${friendId}`);
    const reminderRef = db.collection(`users/${friendId}/notifications`).doc();
    const sender = (await db.doc(`users/${uid}`).get()).get("name") || request.auth.token.name || "A friend";
    const amount = (amountPaise / 100).toLocaleString("en-IN", {minimumFractionDigits: 0, maximumFractionDigits: 2});
    const body = REMINDER_TEMPLATES[templateId](sender, amount);
    await db.runTransaction(async (tx) => {
      const [profile, cooldown] = await Promise.all([tx.get(profileRef), tx.get(cooldownRef)]);
      const coins = Number(profile.get("coins") || 0);
      if (coins < REMINDER_COST) throw new HttpsError("failed-precondition", `You need ${REMINDER_COST} Pockit Coins to send this reminder.`);
      const last = Number(cooldown.get("lastSentAtMillis") || 0);
      if (Date.now() - last < REMINDER_COOLDOWN_MS) throw new HttpsError("resource-exhausted", "You can remind this friend again after 6 hours.");
      tx.set(profileRef, {coins: coins - REMINDER_COST, updatedAt: FieldValue.serverTimestamp()}, {merge: true});
      tx.set(cooldownRef, {lastSentAtMillis: Date.now(), updatedAt: FieldValue.serverTimestamp()}, {merge: true});
      tx.create(reminderRef, {title: "Payment reminder", body, type: "payment_reminder", read: false, timestamp: Date.now(), targetId: uid});
    });
    const target = await db.doc(`users/${friendId}`).get();
    const token = target.get("fcmToken");
    if (token) await getMessaging().send({
      token,
      notification: {title: "🪙 Pockit payment reminder", body},
      data: {type: "payment_reminder", friendId: uid},
      android: {priority: "high", notification: {channelId: "pockit_expenses_channel", sound: "default"}},
    }).catch((error) => console.error("Payment reminder push failed", error));
    return {ok: true, chargedCoins: REMINDER_COST};
  },
);

exports.onWalletTransactionGamification = onDocumentCreated(
  {document: "users/{uid}/transactions/{transactionId}", region: REGION},
  async (event) => {
    const data = event.data?.data();
    if (!data || data.type !== "EXPENSE") return null;
    return award(event.params.uid, `wallet_${event.params.transactionId}`, "EXPENSE_LOGGED");
  },
);

exports.onGoalContributionGamification = onDocumentUpdated(
  {document: "users/{uid}/financeRecords/{recordId}", region: REGION},
  async (event) => {
    const before = event.data?.before.data();
    const after = event.data?.after.data();
    if (!before || !after || after.kind !== "GOAL" || after.status === "DELETED") return null;
    const oldSaved = Number.parseInt(before.direction || "0", 10) || 0;
    const newSaved = Number.parseInt(after.direction || "0", 10) || 0;
    if (newSaved <= oldSaved) return null;
    return award(event.params.uid, `goal_${event.params.recordId}_${newSaved}`, "GOAL_CONTRIBUTION");
  },
);
