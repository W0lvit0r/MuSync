import {
  CasterProgression,
  HitDie,
  MainAbility,
  UpdateClassRequestDTO,
} from "@/types/ClassesTypes";

export interface ClassRulesDraft {
  casterProgression: CasterProgression | null;
  hitDie: HitDie | null;
  mainAbilities: MainAbility[];
  savingThrowProficiencies: MainAbility[];
  spellcastingAbility: MainAbility | null;
}

// The PUT treats absent keys as "unchanged", so an untouched editor sends
// only the name. hitDie and spellcastingAbility are omitted when null: the
// backend can't clear them.
// (casterProgression: null means no DM has ever set it -- distinct from
// NONE -- so an untouched select still showing "NONE" must not send it.)
export function buildUpdateClassPayload(
  name: string,
  rules: ClassRulesDraft,
  touched: boolean,
): UpdateClassRequestDTO {
  if (!touched) return { name };
  return {
    name,
    casterProgression: rules.casterProgression,
    ...(rules.hitDie ? { hitDie: rules.hitDie } : {}),
    mainAbilities: rules.mainAbilities,
    savingThrowProficiencies: rules.savingThrowProficiencies,
    ...(rules.spellcastingAbility ? { spellcastingAbility: rules.spellcastingAbility } : {}),
  };
}
