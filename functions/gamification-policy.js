"use strict";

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

module.exports = {dayDistance, unlockedAchievements};
