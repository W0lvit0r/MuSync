package org.wolvitor.enums;

// A player's per-day scheduling availability. Distinct from ConsentColor -
// same GREEN/YELLOW/RED shape, different domain. Ordinal order is not
// relied upon here (unlike ConsentColor): availability just checks
// "== RED", it never needs a "worst" comparison.
public enum AvailabilityColor {
    GREEN, YELLOW, RED
}
