"use strict";

/*
 * Pure gamification rules shared by the callables and unit tests: streak day maths, achievements,
 * the coins-only spin wheel, XP levels and the theme catalogue. Keep in sync with the Android
 * mirrors in data/gamification/GamificationModels.kt (SpinWheel, levelForXp, StoreTheme).
 */

function dayDistance(previous, current) {
  if (!previous) return Number.POSITIVE_INFINITY;
  const [py, pm, pd] = previous.split("-").map(Number);
  const [cy, cm, cd] = current.split("-").map(Number);
  return Math.round((Date.UTC(cy, cm - 1, cd) - Date.UTC(py, pm - 1, pd)) / 86400000);
}

function unlockedAchievements({transactionCount, goalContributionCount, streak, xp}) {
  const unlocked = [];
  if (transactionCount >= 1) unlocked.push("FIRST_STEP");
  if (streak >= 7) unlocked.push("CONSISTENT_TRACKER");
  if (goalContributionCount >= 3) unlocked.push("GOAL_BUILDER");
  if (xp >= 1500) unlocked.push("MONEY_MASTER");
  return unlocked;
}

/** One-time normalization for profiles created by the removed full-access override. */
function normalizeLegacyFullAccessProfile(profile) {
  if (profile?.fullAccess !== true) return null;
  return {xp: 0, coins: 0, unlockedThemes: ["SUNSHINE"], widgetUnlocked: false};
}

const SPIN_COOLDOWN_MS = 24 * 60 * 60 * 1000;

/**
 * Eight wheel segments in clockwise display order (index 0 sits under the pointer at rest).
 * Rewards are coins only; weights sum to 100 and favour small prizes.
 */
const SPIN_SEGMENTS = Object.freeze([
  {coins: 20, weight: 22},
  {coins: 100, weight: 7},
  {coins: 10, weight: 24},
  {coins: 50, weight: 15},
  {coins: 250, weight: 1},
  {coins: 30, weight: 18},
  {coins: 75, weight: 10},
  {coins: 150, weight: 3},
]);

/** Maps a uniform roll in [0, 100) to a segment index. */
function pickSpinSegment(roll) {
  let cursor = 0;
  for (let index = 0; index < SPIN_SEGMENTS.length; index++) {
    cursor += SPIN_SEGMENTS[index].weight;
    if (roll < cursor) return index;
  }
  return 0;
}

/** Next free spin time; a missing/invalid last spin means a spin is available now. */
function nextSpinAt(lastSpinAtMillis) {
  const last = Number(lastSpinAtMillis || 0);
  return last > 0 ? last + SPIN_COOLDOWN_MS : 0;
}

/** Mirrors levelForXp on Android. */
function levelForXp(xp) {
  const value = Number(xp || 0);
  if (value < 300) return 1;
  if (value < 800) return 2;
  if (value < 1500) return 3;
  if (value < 2500) return 4;
  return 5;
}

/** Theme economy. SUNSHINE is the free default and never needs unlocking. */
const THEMES = Object.freeze({
  SUNSHINE: {coins: 0, minLevel: 1, adUnlock: false},
  MINT: {coins: 250, minLevel: 1, adUnlock: true},
  OCEAN: {coins: 400, minLevel: 1, adUnlock: true},
  AURORA: {coins: 700, minLevel: 2, adUnlock: true},
  CORAL: {coins: 500, minLevel: 2, adUnlock: false},
  LAVENDER: {coins: 650, minLevel: 2, adUnlock: true},
  FOREST: {coins: 800, minLevel: 3, adUnlock: false},
  ROSE: {coins: 900, minLevel: 3, adUnlock: true},
  GRAPHITE: {coins: 1200, minLevel: 4, adUnlock: false},
});

/**
 * Returns null when the theme may be unlocked by [method] ("COINS" or "AD"), else an error code:
 * unknown, owned, level, ad-unavailable or coins.
 */
function themeUnlockBlocker({themeId, method, xp, coins, owned}) {
  const theme = THEMES[themeId];
  if (!theme || themeId === "SUNSHINE") return "unknown";
  if ((owned || []).includes(themeId)) return "owned";
  if (levelForXp(xp) < theme.minLevel) return "level";
  if (method === "AD") return theme.adUnlock ? null : "ad-unavailable";
  return Number(coins || 0) >= theme.coins ? null : "coins";
}

module.exports = {
  dayDistance, unlockedAchievements, normalizeLegacyFullAccessProfile,
  SPIN_COOLDOWN_MS, SPIN_SEGMENTS, pickSpinSegment, nextSpinAt,
  levelForXp, THEMES, themeUnlockBlocker,
};
