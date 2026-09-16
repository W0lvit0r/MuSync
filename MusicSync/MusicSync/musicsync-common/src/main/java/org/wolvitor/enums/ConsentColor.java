package org.wolvitor.enums;

// Ordinal order matters: GREEN < YELLOW < RED is used directly to compute
// the "worst" color across a topic's selections (see ConsentSheetService).
public enum ConsentColor {
    GREEN, YELLOW, RED
}
