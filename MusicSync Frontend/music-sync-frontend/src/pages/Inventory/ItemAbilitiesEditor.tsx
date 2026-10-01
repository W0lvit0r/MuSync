import { useState } from "react";
import { ItemAbilityHandlers } from "@/hooks/useItemCatalog";
import ActionFormModal from "@/pages/DmSpace/ActionFormModal";
import ActionList from "@/pages/DmSpace/ActionList";
import PassiveSection from "@/pages/DmSpace/PassiveSection";
import { ActionDTO, ITEM_EFFECT_TYPES, SkillDefinitionDTO, SpellSummaryDTO } from "@/types/ClassesTypes";
import { AbilityGroup, CatalogItemDTO, splitByAttunement } from "@/types/InventoryTypes";

export const WEAPON_ATTACK_HINT =
  "Generated from the weapon's stats — edit the item to change it.";

interface ItemAbilitiesEditorProps {
  item: CatalogItemDTO;
  skillDefinitions: SkillDefinitionDTO[];
  spells: SpellSummaryDTO[];
  referenceError: string | null;
  handlers: ItemAbilityHandlers;
  onError: (message: string | null) => void;
}

// DM editor for an item's actions and passives, split into "Always" and
// "When attuned". Each section passes its fixed requiresAttunement to the
// shared DM-Space modals.
export default function ItemAbilitiesEditor(props: ItemAbilitiesEditorProps) {
  const groups = splitByAttunement(props.item);
  return (
    <div className="flex flex-col gap-4">
      <AbilityGroupEditor {...props} title="Always" requiresAttunement={false} group={groups.always} />
      <AbilityGroupEditor
        {...props}
        title="When attuned"
        requiresAttunement
        group={groups.attuned}
        disabledHint={
          props.item.isAttunable
            ? undefined
            : "Make the item attunable to add attunement-only actions and passives."
        }
      />
    </div>
  );
}

interface AbilityGroupEditorProps extends ItemAbilitiesEditorProps {
  title: string;
  requiresAttunement: boolean;
  group: AbilityGroup;
  disabledHint?: string;
}

function AbilityGroupEditor({
  item,
  skillDefinitions,
  spells,
  referenceError,
  handlers,
  onError,
  title,
  requiresAttunement,
  group,
  disabledHint,
}: AbilityGroupEditorProps) {
  const [creatingAction, setCreatingAction] = useState(false);
  const [editingAction, setEditingAction] = useState<ActionDTO | null>(null);

  async function handleDeleteAction(action: ActionDTO) {
    if (!window.confirm(`Delete "${action.name}"?`)) return;
    onError(null);
    try {
      await handlers.deleteAction(action.id);
    } catch (err) {
      onError((err as Error).message);
    }
  }

  return (
    <section aria-label={title} className="border border-[#1E1E1E] px-4 py-3">
      <h3 className="text-sm tracking-wide text-[#EDEDED]">{title}</h3>
      {disabledHint ? (
        <p className="mt-1 text-xs text-gray-600">{disabledHint}</p>
      ) : (
        <>
          <div className="mt-2 flex items-center justify-between pb-1">
            <span className="text-xs tracking-wide text-gray-500">Actions</span>
            <button
              onClick={() => setCreatingAction(true)}
              className="text-xs text-gray-400 hover:text-[#EDEDED]"
            >
              + Add Action
            </button>
          </div>
          <ActionList
            actions={group.actions}
            onEdit={setEditingAction}
            onDelete={handleDeleteAction}
            readOnlyHint={(action) => (action.weaponAttack ? WEAPON_ATTACK_HINT : null)}
          />
          <PassiveSection
            passives={group.passives}
            requiresAttunement={requiresAttunement}
            skillDefinitions={skillDefinitions}
            spells={spells}
            referenceError={referenceError}
            onCreatePassive={handlers.createPassive}
            onUpdatePassive={handlers.updatePassive}
            onDeletePassive={handlers.deletePassive}
            onCreateEffect={handlers.createEffect}
            onUpdateEffect={handlers.updateEffect}
            onDeleteEffect={handlers.deleteEffect}
            onError={onError}
            allowedEffectTypes={ITEM_EFFECT_TYPES}
          />
        </>
      )}

      {creatingAction && (
        // Parents may come from either section, so all item actions are siblings.
        <ActionFormModal
          siblingActions={item.actions}
          requiresAttunement={requiresAttunement}
          onClose={() => setCreatingAction(false)}
          onSubmit={handlers.createAction}
        />
      )}

      {editingAction && (
        <ActionFormModal
          initial={editingAction}
          siblingActions={item.actions.filter((a) => a.id !== editingAction.id)}
          requiresAttunement={requiresAttunement}
          onClose={() => setEditingAction(null)}
          onSubmit={(dto) => handlers.updateAction(editingAction.id, dto)}
        />
      )}
    </section>
  );
}
