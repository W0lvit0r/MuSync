import { vi } from "vitest";
import { UseSpellSearchResult } from "@/hooks/useSpellSearch";
import { GrantedSpell, SpellbookEntry } from "@/types/CharacterSheetTypes";
import { PageDTO, SpellDTO } from "@/types/SpellsTypes";

export function makeSpell(overrides: Partial<SpellDTO> = {}): SpellDTO {
  return {
    id: 42,
    campaignId: null,
    name: "Fireball",
    level: 3,
    school: "EVOCATION",
    castingTime: "ACTION",
    castingTimeAmount: 1,
    rangeType: "RANGED",
    rangeFeet: 150,
    areaOfEffectShape: "SPHERE",
    areaOfEffectSize: 20,
    areaOfEffectSize2: null,
    verbalComponent: true,
    somaticComponent: true,
    materialComponent: true,
    materialDescription: "A tiny ball of bat guano and sulfur.",
    concentration: false,
    ritual: false,
    duration: 0,
    durationUnit: "INSTANTANEOUS",
    description: "A bright streak flashes from your pointing finger.",
    higherLevelDescription: "The damage increases by 1d6 for each slot level above 3rd.",
    upcastRows: [],
    targetCount: null,
    attackRoll: false,
    saveAbility: null,
    classification: "OTHER",
    damages: [],
    ...overrides,
  };
}

// Shared across Tasks 3-6 (spells-e4 ruling R7). Previously a typed factory
// local to spellsUtils.test.ts (Task 2) -- moved here rather than kept as
// two copies. Built with makeSpell(), never `as never`: an `as never` cast
// is exactly how the mechanics fields (attackRoll/saveAbility/classification/
// damages) stayed missing from SpellDTO undetected (A6).
export function makeSpellbookEntry(overrides: Partial<SpellbookEntry> = {}): SpellbookEntry {
  return {
    spell: makeSpell({
      id: 1,
      name: "Fireball",
      level: 3,
      school: "EVOCATION",
      castingTime: "ACTION",
      attackRoll: false,
      saveAbility: "DEX",
      classification: "SAVE",
    }),
    classId: 1,
    className: "Wizard",
    prepared: false,
    castLevel: 3,
    resolved: null,
    unlisted: false,
    changedByNonOwner: false,
    changedByName: null,
    changedAt: null,
    ...overrides,
  };
}

// E2 sheet-parity Task 9. Shared across spellsUtils/SpellSelectionView/
// SpellsModal tests -- a Spellbook.granted row, distinct from SpellbookEntry
// (no full SpellDTO; see GrantedSpell's own comment on CharacterSheetTypes).
export function makeGrantedSpell(overrides: Partial<GrantedSpell> = {}): GrantedSpell {
  return {
    spellEffectId: 50,
    characterPickId: null,
    characterFeatPickId: null,
    atWill: false,
    ability: null,
    saveDc: null,
    attackBonus: null,
    spellId: 100,
    spellName: "Misty Step",
    spellLevel: 2,
    accessType: "LIMITED",
    useCost: 1,
    maxUses: 1,
    regainAt: "LONG_REST",
    used: 0,
    featureName: "Fey Step",
    sourceName: "Fey Ancestry",
    characterFeatId: null,
    featureId: 30,
    ...overrides,
  };
}

export function makePage(
  spells: SpellDTO[],
  overrides: Partial<PageDTO<SpellDTO>> = {},
): PageDTO<SpellDTO> {
  return {
    content: spells,
    page: 0,
    size: 20,
    totalElements: spells.length,
    totalPages: spells.length > 0 ? 1 : 0,
    ...overrides,
  };
}

export function fakeSpellSearch(overrides: Partial<UseSpellSearchResult> = {}): UseSpellSearchResult {
  return {
    filters: { name: "", level: null, school: null },
    page: 0,
    result: makePage([makeSpell()]),
    loading: false,
    error: null,
    setFilters: vi.fn(),
    setPage: vi.fn(),
    refresh: vi.fn(),
    createSpell: vi.fn(),
    updateSpell: vi.fn(),
    ...overrides,
  };
}
