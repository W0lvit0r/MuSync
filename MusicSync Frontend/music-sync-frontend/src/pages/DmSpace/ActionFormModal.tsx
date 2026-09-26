import { useState } from "react";
import ModalShell from "@/pages/PotionCraft/ModalShell";
import { Ability } from "@/types/CharacterSheetTypes";
import {
  ACTION_TYPES,
  ActionDTO,
  ActionRequestDTO,
  ActionType,
  DAMAGE_TYPES,
  DamageRequestDTO,
  DamageType,
  DICE,
  Die,
  MAIN_ABILITIES,
  MainAbility,
  TIME_UNITS,
  TimeUnit,
  validateDamageScalingRows,
  validateUseCost,
  VALUE_SOURCE_LABELS,
  VALUE_SOURCES,
  ValueSource,
} from "@/types/ClassesTypes";
import { actionHasChildren, getEligibleParentActions } from "./actionEligibility";
import DamageScalingRowsEditor from "./DamageScalingRowsEditor";

export interface ActionFormModalProps {
  initial?: ActionDTO;
  siblingActions: ActionDTO[];
  // Copied into every submitted body when defined. Item action PUTs are full
  // replacements, so the item editor always passes its section's flag. Its
  // presence (regardless of true/false) is also how this form tells an item
  // action apart from a feature action -- feature callers never pass it.
  requiresAttunement?: boolean;
  // Whether the owning feature currently has any uses configured (usesSource
  // set, or the legacy maxUses). Feature callers (FeatureTree.tsx) always
  // pass this explicitly; item callers never do (an item action never has
  // useCost -- the backend rejects the key entirely on that path). Passing
  // it explicitly is what makes useCost: 1 get sent for a feature action
  // whose feature has no uses, vs. omitting the key entirely for an item
  // action.
  featureHasUses?: boolean;
  onClose: () => void;
  onSubmit: (dto: ActionRequestDTO) => Promise<void>;
}

export default function ActionFormModal({
  initial,
  siblingActions,
  requiresAttunement,
  featureHasUses,
  onClose,
  onSubmit,
}: ActionFormModalProps) {
  // requiresAttunement is only ever passed by the item editors (see the
  // props doc above); its presence, not its value, is the item/feature
  // discriminator here.
  const isItemAction = requiresAttunement !== undefined;
  const [actionType, setActionType] = useState<ActionType>(
    initial?.actionType ?? "ACTION",
  );
  const [name, setName] = useState(initial?.name ?? "");
  const [description, setDescription] = useState(initial?.description ?? "");
  const [isAttack, setIsAttack] = useState(initial?.isAttack ?? false);
  const [parentActionId, setParentActionId] = useState<number | null>(
    initial?.parentActionId ?? null,
  );
  const [mainAbility, setMainAbility] = useState<MainAbility>(
    initial?.mainAbility ?? "STR",
  );
  const [range, setRange] = useState(initial?.range ?? 5);
  const [durationAmount, setDurationAmount] = useState(
    initial?.durationAmount ?? 1,
  );
  const [durationUnit, setDurationUnit] = useState<TimeUnit>(
    initial?.durationUnit ?? "ROUNDS",
  );
  const [damages, setDamages] = useState<DamageRequestDTO[]>(
    initial?.damages.map((d) => ({
      die: d.die,
      amount: d.amount,
      baseDamage: d.baseDamage,
      damageType: d.damageType,
      valueSource: d.valueSource ?? "FLAT",
      abilityRef: d.abilityRef ?? null,
      castQuantity: d.castQuantity ?? 1,
      scalingRows: d.scalingRows ?? [],
    })) ?? [],
  );
  // "" = no modifier (sent as absent, which the BE stores as null).
  const [attackModifier, setAttackModifier] = useState(
    initial?.attackModifier != null ? String(initial.attackModifier) : "",
  );
  // Only rendered/validated when featureHasUses is defined; see the
  // featureHasUses prop doc for why an item action never touches this.
  const [useCost, setUseCost] = useState(
    initial?.useCost != null ? String(initial.useCost) : "1",
  );
  const [submitting, setSubmitting] = useState(false);
  const [error, setError] = useState<string | null>(null);

  const isAttackLocked = initial
    ? actionHasChildren(siblingActions, initial.id)
    : false;
  const eligibleParents = getEligibleParentActions(
    siblingActions,
    initial?.id ?? null,
  );

  function addDamageRow() {
    if (damages.length >= 2) return;
    setDamages((prev) => [
      ...prev,
      {
        die: "D6",
        amount: 1,
        baseDamage: null,
        damageType: "SLASHING",
        valueSource: "FLAT",
        abilityRef: null,
        castQuantity: 1,
        scalingRows: [],
      },
    ]);
  }

  function removeDamageRow(index: number) {
    setDamages((prev) => prev.filter((_, i) => i !== index));
  }

  function updateDamageRow(index: number, fields: Partial<DamageRequestDTO>) {
    setDamages((prev) =>
      prev.map((d, i) => (i === index ? { ...d, ...fields } : d)),
    );
  }

  async function handleSubmit() {
    if (!name.trim()) {
      setError("Name is required.");
      return;
    }
    if (name.trim().length > 120) {
      setError("Name must be at most 120 characters.");
      return;
    }
    if (!description.trim()) {
      setError("Description is required.");
      return;
    }
    if (
      isAttack &&
      attackModifier.trim() !== "" &&
      !Number.isInteger(Number(attackModifier))
    ) {
      setError("Attack modifier must be a whole number.");
      return;
    }
    if (featureHasUses === true) {
      const useCostError = validateUseCost(Number(useCost));
      if (useCostError) {
        setError(useCostError);
        return;
      }
    }
    if (isAttack) {
      for (const damage of damages) {
        // I3: the ability <select> stores "" for its "Select…" placeholder
        // (never null/undefined -- a controlled <select>'s value is always
        // a string), so this must check for "" explicitly rather than
        // relying on a nullish check the way the submit-time mapping below
        // does for the same reason.
        if (damage.valueSource === "ABILITY_MODIFIER" && !damage.abilityRef) {
          setError("Pick an ability for ability-modifier damage.");
          return;
        }
        const scalingError = validateDamageScalingRows(damage.scalingRows ?? []);
        if (scalingError) {
          setError(scalingError);
          return;
        }
      }
    }
    setSubmitting(true);
    setError(null);
    try {
      // parentActionId is omitted entirely (not sent as null) when no
      // parent is selected, matching the contract's minimal request
      // examples and the "optional" field semantics of ActionRequestDTO.
      const attunement =
        requiresAttunement !== undefined ? { requiresAttunement } : {};
      // useCost is never touched on the item path (the backend rejects the
      // key there); on the feature path it's always sent explicitly -- 1
      // when the feature has no uses (matching the backend's ">1 needs
      // uses" default), the chosen value otherwise.
      const useCostFields: Partial<ActionRequestDTO> =
        featureHasUses === undefined ? {} : { useCost: featureHasUses ? Number(useCost) : 1 };
      // Every damage always sends its full explicit shape (Global
      // Constraint): scalingRows possibly [], abilityRef null unless
      // ABILITY_MODIFIER, never relying on the backend's null-carry-over.
      const explicitDamages: DamageRequestDTO[] = damages.map((d) => ({
        die: d.die,
        amount: d.amount,
        baseDamage: d.baseDamage,
        damageType: d.damageType,
        valueSource: d.valueSource ?? "FLAT",
        // I3: `|| null`, not `?? null` -- the ability <select> stores "" for
        // its "Select…" placeholder (a controlled <select>'s value is never
        // null/undefined), and "" is not nullish, so `??` let it straight
        // through onto the wire as abilityRef: "". The validation above
        // already blocks this for isAttack, but this stays an explicit
        // "" -> null map regardless (Ability values are themselves always
        // truthy, so `||` is exactly as safe as an explicit "" check here).
        abilityRef: d.valueSource === "ABILITY_MODIFIER" ? d.abilityRef || null : null,
        castQuantity: d.castQuantity ?? 1,
        scalingRows: d.scalingRows ?? [],
      }));
      const dto: ActionRequestDTO = isAttack
        ? {
            actionType,
            isAttack: true,
            name: name.trim(),
            description: description.trim(),
            ...(parentActionId !== null && { parentActionId }),
            mainAbility,
            range,
            durationAmount,
            durationUnit,
            damages: explicitDamages,
            ...(attackModifier.trim() !== "" && {
              attackModifier: Number(attackModifier),
            }),
            ...attunement,
            ...useCostFields,
          }
        : {
            actionType,
            isAttack: false,
            name: name.trim(),
            description: description.trim(),
            ...(parentActionId !== null && { parentActionId }),
            ...attunement,
            ...useCostFields,
          };
      await onSubmit(dto);
      onClose();
    } catch (err) {
      setError((err as Error).message);
    } finally {
      setSubmitting(false);
    }
  }

  return (
    <ModalShell>
      <div className="flex items-center justify-between">
        <h2 className="text-lg tracking-wide text-[#EDEDED]">
          {initial ? "Edit Action" : "New Action"}
        </h2>
        <button
          onClick={onClose}
          className="text-gray-500 transition hover:text-[#EDEDED]"
        >
          ✕
        </button>
      </div>

      <div className="mt-4 flex max-h-[70vh] flex-col gap-3 overflow-y-auto">
        <label className="text-xs tracking-wide text-gray-500">
          Action type
          <select
            value={actionType}
            onChange={(e) => setActionType(e.target.value as ActionType)}
            className="mt-1 w-full border border-[#2A2A2A] bg-[#111111] px-2 py-1 text-sm text-[#EDEDED]"
          >
            {ACTION_TYPES.map((type) => (
              <option key={type} value={type}>
                {type}
              </option>
            ))}
          </select>
        </label>

        <label className="text-xs tracking-wide text-gray-500">
          Name
          <input
            type="text"
            value={name}
            onChange={(e) => setName(e.target.value)}
            className="mt-1 w-full border border-[#2A2A2A] bg-[#111111] px-2 py-1 text-sm text-[#EDEDED] focus:outline-none"
          />
        </label>

        <label className="text-xs tracking-wide text-gray-500">
          Description
          <input
            type="text"
            value={description}
            onChange={(e) => setDescription(e.target.value)}
            className="mt-1 w-full border border-[#2A2A2A] bg-[#111111] px-2 py-1 text-sm text-[#EDEDED] focus:outline-none"
          />
        </label>

        <label className="text-xs tracking-wide text-gray-500">
          Parent action
          <select
            value={parentActionId ?? ""}
            disabled={isAttackLocked}
            onChange={(e) =>
              setParentActionId(e.target.value === "" ? null : Number(e.target.value))
            }
            className="mt-1 w-full border border-[#2A2A2A] bg-[#111111] px-2 py-1 text-sm text-[#EDEDED]"
          >
            <option value="">None</option>
            {eligibleParents.map((a) => (
              <option key={a.id} value={a.id}>
                {a.name}
              </option>
            ))}
          </select>
        </label>

        <label className="flex items-center gap-2 text-xs tracking-wide text-gray-500">
          <input
            type="checkbox"
            checked={isAttack}
            disabled={isAttackLocked}
            onChange={(e) => setIsAttack(e.target.checked)}
          />
          Is attack?
        </label>
        {isAttackLocked && (
          <p className="text-xs text-gray-600">
            This action can&apos;t become an attack or be given a parent while it
            has its own Sub-Actions.
          </p>
        )}

        {/* Only shown for a feature action whose feature has uses -- hidden
            otherwise, and 1 is still sent explicitly on the feature path
            (see the featureHasUses prop doc). Never shown or sent on the
            item path (backend rejects the key there). */}
        {featureHasUses === true && (
          <label className="text-xs tracking-wide text-gray-500">
            Use cost
            <input
              type="number"
              min={1}
              value={useCost}
              onChange={(e) => setUseCost(e.target.value)}
              className="mt-1 w-full border border-[#2A2A2A] bg-[#111111] px-2 py-1 text-sm text-[#EDEDED] focus:outline-none"
            />
          </label>
        )}

        {isAttack && (
          <>
            <div className="flex gap-3">
              <label className="flex-1 text-xs tracking-wide text-gray-500">
                Main ability
                <select
                  value={mainAbility}
                  onChange={(e) => setMainAbility(e.target.value as MainAbility)}
                  className="mt-1 w-full border border-[#2A2A2A] bg-[#111111] px-2 py-1 text-sm text-[#EDEDED]"
                >
                  {MAIN_ABILITIES.map((ability) => (
                    <option key={ability} value={ability}>
                      {ability}
                    </option>
                  ))}
                </select>
              </label>
              <label className="flex-1 text-xs tracking-wide text-gray-500">
                Range (ft)
                <input
                  type="number"
                  min={0}
                  value={range}
                  onChange={(e) => setRange(Number(e.target.value))}
                  className="mt-1 w-full border border-[#2A2A2A] bg-[#111111] px-2 py-1 text-sm text-[#EDEDED] focus:outline-none"
                />
              </label>
            </div>

            <label className="text-xs tracking-wide text-gray-500">
              Attack modifier
              <input
                type="number"
                step={1}
                value={attackModifier}
                placeholder="none"
                onChange={(e) => setAttackModifier(e.target.value)}
                className="mt-1 w-full border border-[#2A2A2A] bg-[#111111] px-2 py-1 text-sm text-[#EDEDED] focus:outline-none"
              />
            </label>

            <div className="flex gap-3">
              <label className="flex-1 text-xs tracking-wide text-gray-500">
                Duration amount
                <input
                  type="number"
                  min={1}
                  value={durationAmount}
                  onChange={(e) => setDurationAmount(Number(e.target.value))}
                  className="mt-1 w-full border border-[#2A2A2A] bg-[#111111] px-2 py-1 text-sm text-[#EDEDED] focus:outline-none"
                />
              </label>
              <label className="flex-1 text-xs tracking-wide text-gray-500">
                Duration unit
                <select
                  value={durationUnit}
                  onChange={(e) => setDurationUnit(e.target.value as TimeUnit)}
                  className="mt-1 w-full border border-[#2A2A2A] bg-[#111111] px-2 py-1 text-sm text-[#EDEDED]"
                >
                  {TIME_UNITS.map((unit) => (
                    <option key={unit} value={unit}>
                      {unit}
                    </option>
                  ))}
                </select>
              </label>
            </div>

            <div>
              <div className="flex items-center justify-between">
                <span className="text-xs tracking-wide text-gray-500">Damages</span>
                <button
                  type="button"
                  onClick={addDamageRow}
                  disabled={damages.length >= 2}
                  className="text-xs text-gray-400 hover:text-[#EDEDED] disabled:cursor-not-allowed disabled:opacity-40"
                >
                  + Add Damage
                </button>
              </div>
              {damages.map((damage, index) => (
                <div
                  key={index}
                  className="mt-2 flex flex-col gap-2 border border-[#2A2A2A] p-2"
                >
                  <div className="flex items-end gap-2">
                    <label className="flex-1 text-xs tracking-wide text-gray-500">
                      {`Die ${index + 1}`}
                      <select
                        value={damage.die}
                        onChange={(e) =>
                          updateDamageRow(index, { die: e.target.value as Die })
                        }
                        className="mt-1 w-full border border-[#2A2A2A] bg-[#111111] px-2 py-1 text-sm text-[#EDEDED]"
                      >
                        {DICE.map((die) => (
                          <option key={die} value={die}>
                            {die}
                          </option>
                        ))}
                      </select>
                    </label>
                    <label className="w-16 text-xs tracking-wide text-gray-500">
                      {`Amount ${index + 1}`}
                      <input
                        type="number"
                        min={1}
                        value={damage.amount}
                        onChange={(e) =>
                          updateDamageRow(index, { amount: Number(e.target.value) })
                        }
                        className="mt-1 w-full border border-[#2A2A2A] bg-[#111111] px-2 py-1 text-sm text-[#EDEDED] focus:outline-none"
                      />
                    </label>
                    <label className="flex-1 text-xs tracking-wide text-gray-500">
                      {`Damage type ${index + 1}`}
                      <select
                        value={damage.damageType}
                        onChange={(e) =>
                          updateDamageRow(index, { damageType: e.target.value as DamageType })
                        }
                        className="mt-1 w-full border border-[#2A2A2A] bg-[#111111] px-2 py-1 text-sm text-[#EDEDED]"
                      >
                        {DAMAGE_TYPES.map((type) => (
                          <option key={type} value={type}>
                            {type}
                          </option>
                        ))}
                      </select>
                    </label>
                    <button
                      type="button"
                      aria-label={`Remove damage ${index + 1}`}
                      onClick={() => removeDamageRow(index)}
                      className="mb-1 text-xs text-gray-400 hover:text-red-400"
                    >
                      ✕
                    </button>
                  </div>

                  <div className="flex items-end gap-2">
                    <label className="flex-1 text-xs tracking-wide text-gray-500">
                      {`Value source ${index + 1}`}
                      <select
                        value={damage.valueSource ?? "FLAT"}
                        onChange={(e) =>
                          updateDamageRow(index, { valueSource: e.target.value as ValueSource })
                        }
                        className="mt-1 w-full border border-[#2A2A2A] bg-[#111111] px-2 py-1 text-sm text-[#EDEDED]"
                      >
                        {VALUE_SOURCES.map((source) => (
                          <option
                            key={source}
                            value={source}
                            title={
                              source === "LEVEL" && isItemAction
                                ? "Total character level"
                                : undefined
                            }
                          >
                            {VALUE_SOURCE_LABELS[source]}
                          </option>
                        ))}
                      </select>
                    </label>
                    {damage.valueSource === "ABILITY_MODIFIER" && (
                      <label className="flex-1 text-xs tracking-wide text-gray-500">
                        {`Ability ${index + 1}`}
                        <select
                          value={damage.abilityRef ?? ""}
                          onChange={(e) =>
                            updateDamageRow(index, { abilityRef: e.target.value as Ability })
                          }
                          className="mt-1 w-full border border-[#2A2A2A] bg-[#111111] px-2 py-1 text-sm text-[#EDEDED]"
                        >
                          <option value="">Select…</option>
                          {MAIN_ABILITIES.map((ability) => (
                            <option key={ability} value={ability}>
                              {ability}
                            </option>
                          ))}
                        </select>
                      </label>
                    )}
                    <label className="w-20 text-xs tracking-wide text-gray-500">
                      {`Cast quantity ${index + 1}`}
                      <input
                        type="number"
                        min={1}
                        value={damage.castQuantity ?? 1}
                        onChange={(e) =>
                          updateDamageRow(index, { castQuantity: Number(e.target.value) })
                        }
                        className="mt-1 w-full border border-[#2A2A2A] bg-[#111111] px-2 py-1 text-sm text-[#EDEDED] focus:outline-none"
                      />
                    </label>
                  </div>

                  <div className="text-xs tracking-wide text-gray-500">
                    {`Scaling rows ${index + 1}`}
                    <div className="mt-1">
                      <DamageScalingRowsEditor
                        value={damage.scalingRows ?? []}
                        onChange={(rows) => updateDamageRow(index, { scalingRows: rows })}
                      />
                    </div>
                  </div>
                </div>
              ))}
            </div>
          </>
        )}
      </div>

      {error && <p className="mt-2 text-xs text-red-500">{error}</p>}

      <div className="mt-4 flex justify-end gap-3">
        <button
          onClick={onClose}
          className="border border-[#2A2A2A] bg-[#111111] px-4 py-2 text-sm text-gray-400 transition hover:bg-[#1A1A1A]"
        >
          Cancel
        </button>
        <button
          onClick={handleSubmit}
          disabled={submitting}
          className="border border-[#2A2A2A] bg-[#151515] px-4 py-2 text-sm text-[#EDEDED] transition hover:bg-[#1E1E1E] disabled:cursor-not-allowed disabled:opacity-40"
        >
          {submitting ? "Saving..." : "Save"}
        </button>
      </div>
    </ModalShell>
  );
}
