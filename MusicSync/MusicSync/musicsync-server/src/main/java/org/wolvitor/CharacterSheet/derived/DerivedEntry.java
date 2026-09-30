package org.wolvitor.CharacterSheet.derived;

// A derived value keyed by what it belongs to (a speed type, a sense, ...).
public record DerivedEntry<T>(T type, Derived derived) {
}
