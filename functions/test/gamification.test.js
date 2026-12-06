"use strict";

const test = require("node:test");
const assert = require("node:assert/strict");
const {dayDistance, unlockedAchievements} = require("../gamification-policy");

test("dayDistance handles consecutive calendar days", () => {
  assert.equal(dayDistance("2026-11-30", "2026-12-01"), 1);
  assert.equal(dayDistance("2026-12-01", "2026-12-01"), 0);
  assert.equal(dayDistance("2026-12-01", "2026-12-03"), 2);
});

test("achievements unlock only at their thresholds", () => {
  assert.deepEqual(unlockedAchievements({transactionCount: 0, goalContributionCount: 2, streak: 6, xp: 1499}), []);
  assert.deepEqual(
    unlockedAchievements({transactionCount: 1, goalContributionCount: 3, streak: 7, xp: 1500}),
    ["FIRST_STEP", "CONSISTENT_TRACKER", "GOAL_BUILDER", "MONEY_MASTER"],
  );
});

const {SPIN_SEGMENTS, pickSpinSegment, nextSpinAt, SPIN_COOLDOWN_MS, levelForXp, themeUnlockBlocker} = require("../gamification-policy");

test("spin wheel has eight coin-only segments whose weights sum to 100", () => {
  assert.equal(SPIN_SEGMENTS.length, 8);
  assert.equal(SPIN_SEGMENTS.reduce((sum, segment) => sum + segment.weight, 0), 100);
  for (const segment of SPIN_SEGMENTS) assert.deepEqual(Object.keys(segment).sort(), ["coins", "weight"]);
});

test("every roll maps to a segment matching the weight table", () => {
  const hits = new Array(8).fill(0);
  for (let roll = 0; roll < 100; roll++) hits[pickSpinSegment(roll)]++;
  assert.deepEqual(hits, SPIN_SEGMENTS.map((segment) => segment.weight));
});

test("free spin cooldown is a rolling 24 hours", () => {
  assert.equal(nextSpinAt(0), 0);
  assert.equal(nextSpinAt(1_000), 1_000 + SPIN_COOLDOWN_MS);
  assert.equal(SPIN_COOLDOWN_MS, 86_400_000);
});

test("theme unlocks respect ownership, level, ad eligibility and balance", () => {
  assert.equal(levelForXp(299), 1);
  assert.equal(levelForXp(300), 2);
  assert.equal(themeUnlockBlocker({themeId: "SUNSHINE", method: "COINS", xp: 0, coins: 9999, owned: []}), "unknown");
  assert.equal(themeUnlockBlocker({themeId: "MINT", method: "COINS", xp: 0, coins: 250, owned: []}), null);
  assert.equal(themeUnlockBlocker({themeId: "MINT", method: "COINS", xp: 0, coins: 249, owned: []}), "coins");
  assert.equal(themeUnlockBlocker({themeId: "MINT", method: "AD", xp: 0, coins: 0, owned: []}), null);
  assert.equal(themeUnlockBlocker({themeId: "MINT", method: "AD", xp: 0, coins: 0, owned: ["MINT"]}), "owned");
  assert.equal(themeUnlockBlocker({themeId: "CORAL", method: "COINS", xp: 0, coins: 9999, owned: []}), "level");
  assert.equal(themeUnlockBlocker({themeId: "CORAL", method: "AD", xp: 300, coins: 0, owned: []}), "ad-unavailable");
});
