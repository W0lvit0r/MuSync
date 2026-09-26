// Shared percent-of-max calculation for progress/remaining-time bars across
// RecipeCard, LearningModal, and BrewingModal. Guards divide-by-zero (a
// `max` of 0 returns 0 instead of NaN) and clamps to [0, 100].
export function toPercent(value: number, max: number): number {
  if (max <= 0) return 0;
  return Math.min(100, Math.max(0, Math.round((value / max) * 100)));
}
