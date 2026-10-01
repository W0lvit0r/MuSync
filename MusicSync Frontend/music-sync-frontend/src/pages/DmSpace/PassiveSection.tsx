import { useMemo, useState } from "react";
import { Pencil, Trash2 } from "lucide-react";
import {
  EffectDTO,
  EffectRequestDTO,
  EffectType,
  PassiveDTO,
  PassiveRequestDTO,
  SkillDefinitionDTO,
  SpellSummaryDTO,
} from "@/types/ClassesTypes";
import { useProficiencyLabels } from "@/hooks/useProficiencyLabels";
import EffectFormModal from "./EffectFormModal";
import PassiveFormModal from "./PassiveFormModal";
import { buildEffectLookups, EffectLookups, summarizeEffect } from "./effectUtils";

// A list of passives with add/edit/delete and their effects. Callbacks are
// already bound to the owner (class feature or item) by the caller.
export interface PassiveSectionProps {
  passives: PassiveDTO[];
  // Section heading; defaults to "Passives".
  title?: string;
  // Item sections pass their fixed flag; class features leave it undefined.
  requiresAttunement?: boolean;
  skillDefinitions: SkillDefinitionDTO[];
  spells: SpellSummaryDTO[];
  referenceError: string | null;
  onCreatePassive: (dto: PassiveRequestDTO) => Promise<void>;
  onUpdatePassive: (passiveId: number, dto: PassiveRequestDTO) => Promise<void>;
  onDeletePassive: (passiveId: number) => Promise<void>;
  onCreateEffect: (passiveId: number, dto: EffectRequestDTO) => Promise<void>;
  onUpdateEffect: (
    passiveId: number,
    effectType: EffectType,
    effectId: number,
    dto: EffectRequestDTO,
  ) => Promise<void>;
  onDeleteEffect: (
    passiveId: number,
    effectType: EffectType,
    effectId: number,
  ) => Promise<void>;
  onError: (message: string | null) => void;
  // Hides every add/edit/delete control (a global SRD class's feature).
  readOnly?: boolean;
  // Effect types the add modal offers; items leave PROFICIENCY out (A10).
  allowedEffectTypes?: EffectType[];
  // A class's own features may flag a proficiency grant first-class-only (A11).
  allowFirstClassOnly?: boolean;
}

export default function PassiveSection({
  passives,
  title = "Passives",
  requiresAttunement,
  skillDefinitions,
  spells,
  referenceError,
  onCreatePassive,
  onUpdatePassive,
  onDeletePassive,
  onCreateEffect,
  onUpdateEffect,
  onDeleteEffect,
  onError,
  readOnly = false,
  allowedEffectTypes,
  allowFirstClassOnly = false,
}: PassiveSectionProps) {
  const [showCreateModal, setShowCreateModal] = useState(false);
  const [editingPassive, setEditingPassive] = useState<PassiveDTO | null>(null);
  const [effectModalPassive, setEffectModalPassive] = useState<PassiveDTO | null>(null);
  const [editingEffect, setEditingEffect] = useState<{
    passive: PassiveDTO;
    effect: EffectDTO;
  } | null>(null);

  const { labels: proficiencyLabels, failed: proficiencyLabelsFailed } = useProficiencyLabels();
  const lookups = useMemo<EffectLookups>(
    () => buildEffectLookups(skillDefinitions, spells, proficiencyLabels),
    [skillDefinitions, spells, proficiencyLabels],
  );

  async function run(mutation: () => Promise<void>) {
    onError(null);
    try {
      await mutation();
    } catch (err) {
      onError((err as Error).message);
    }
  }

  function handleDeletePassive(passive: PassiveDTO) {
    if (
      window.confirm(
        `Delete "${passive.name}" and its ${passive.effects.length} effect(s)?`,
      )
    ) {
      run(() => onDeletePassive(passive.id));
    }
  }

  function handleDeleteEffect(passive: PassiveDTO, effect: EffectDTO, summary: string) {
    if (window.confirm(`Delete effect "${summary}"?`)) {
      run(() => onDeleteEffect(passive.id, effect.effectType, effect.id));
    }
  }

  return (
    <div className="mt-2 border-t border-[#1A1A1A] pt-2">
      <div className="flex items-center justify-between pb-2">
        <span className="text-xs tracking-wide text-gray-500">{title}</span>
        {!readOnly && (
          <button
            onClick={() => setShowCreateModal(true)}
            className="text-xs text-gray-400 hover:text-[#EDEDED]"
          >
            + Add Passive
          </button>
        )}
      </div>

      {passives.length === 0 ? (
        <p className="py-1 text-xs text-gray-600">No passives yet.</p>
      ) : (
        passives.map((passive) => (
          <div key={passive.id} className="py-1">
            <div className="group flex items-center gap-2 text-sm text-gray-300">
              <span className="flex-1">{passive.name}</span>
              {!readOnly && (
                <>
                  <button
                    aria-label={`Edit passive ${passive.name}`}
                    onClick={() => setEditingPassive(passive)}
                    className="hidden shrink-0 group-hover:block"
                  >
                    <Pencil className="size-3 text-gray-400 hover:text-[#EDEDED]" />
                  </button>
                  <button
                    aria-label={`Delete passive ${passive.name}`}
                    onClick={() => handleDeletePassive(passive)}
                    className="hidden shrink-0 group-hover:block"
                  >
                    <Trash2 className="size-3 text-gray-400 hover:text-red-400" />
                  </button>
                </>
              )}
            </div>
            <p className="whitespace-pre-line text-xs text-gray-500">
              {passive.description}
            </p>
            <ul className="mt-1 pl-4">
              {passive.effects.length === 0 && (
                <li className="text-xs text-gray-600">No effects.</li>
              )}
              {passive.effects.map((effect) => {
                const summary = summarizeEffect(effect, lookups);
                return (
                  <li
                    // Effect ids are only unique per subtype table.
                    key={`${effect.effectType}-${effect.id}`}
                    className="group flex items-center gap-2 text-xs text-gray-400"
                  >
                    <span className="flex-1">{summary}</span>
                    {!readOnly && (
                      <>
                        <button
                          aria-label={`Edit effect ${summary}`}
                          onClick={() => setEditingEffect({ passive, effect })}
                          className="hidden shrink-0 group-hover:block"
                        >
                          <Pencil className="size-3 text-gray-400 hover:text-[#EDEDED]" />
                        </button>
                        <button
                          aria-label={`Delete effect ${summary}`}
                          onClick={() => handleDeleteEffect(passive, effect, summary)}
                          className="hidden shrink-0 group-hover:block"
                        >
                          <Trash2 className="size-3 text-gray-400 hover:text-red-400" />
                        </button>
                      </>
                    )}
                  </li>
                );
              })}
              {!readOnly && (
                <li>
                  <button
                    aria-label={`+ Add Effect to ${passive.name}`}
                    onClick={() => setEffectModalPassive(passive)}
                    className="text-xs text-gray-400 hover:text-[#EDEDED]"
                  >
                    + Add Effect
                  </button>
                </li>
              )}
            </ul>
          </div>
        ))
      )}

      {showCreateModal && (
        <PassiveFormModal
          requiresAttunement={requiresAttunement}
          onClose={() => setShowCreateModal(false)}
          onSubmit={onCreatePassive}
        />
      )}

      {editingPassive && (
        <PassiveFormModal
          requiresAttunement={requiresAttunement}
          initial={editingPassive}
          onClose={() => setEditingPassive(null)}
          onSubmit={(dto) => onUpdatePassive(editingPassive.id, dto)}
        />
      )}

      {effectModalPassive && (
        <EffectFormModal
          skillDefinitions={skillDefinitions}
          spells={spells}
          referenceError={referenceError}
          proficiencyLabels={proficiencyLabels}
          proficiencyLabelsFailed={proficiencyLabelsFailed}
          allowedEffectTypes={allowedEffectTypes}
          allowFirstClassOnly={allowFirstClassOnly}
          onClose={() => setEffectModalPassive(null)}
          onSubmit={(dto) => onCreateEffect(effectModalPassive.id, dto)}
        />
      )}

      {editingEffect && (
        <EffectFormModal
          initial={editingEffect.effect}
          skillDefinitions={skillDefinitions}
          spells={spells}
          referenceError={referenceError}
          proficiencyLabels={proficiencyLabels}
          proficiencyLabelsFailed={proficiencyLabelsFailed}
          allowedEffectTypes={allowedEffectTypes}
          allowFirstClassOnly={allowFirstClassOnly}
          onClose={() => setEditingEffect(null)}
          onSubmit={(dto) =>
            onUpdateEffect(
              editingEffect.passive.id,
              editingEffect.effect.effectType,
              editingEffect.effect.id,
              dto,
            )
          }
        />
      )}
    </div>
  );
}
