import { vi } from "vitest";
import { UseSpellSearchResult } from "@/hooks/useSpellSearch";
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
