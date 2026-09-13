package org.wolvitor.enums;

// Deliberately not java.util.concurrent.TimeUnit -- this is an Action's
// Duration unit (SECONDS..DAYS, plus the D&D-specific ROUNDS), a small,
// unrelated domain enum. Never import java.util.concurrent.TimeUnit
// alongside this one in the same file.
public enum TimeUnit {
    SECONDS, MINUTES, HOURS, DAYS, ROUNDS
}
