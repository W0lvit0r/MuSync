package org.wolvitor.enums;

// D1 (subclasses spec): what a Feature is. GRANTED is the only kind that
// existed before V29 and the default for every older row.
public enum FeatureKind {
    GRANTED,
    CHOICE,
    SUBCLASS_SELECTION,
    OPTION
}
