import { cn } from "@/lib/utils";
import { EffectLookups, summarizeEffect } from "@/pages/DmSpace/effectUtils";
import { ActionDTO } from "@/types/ClassesTypes";
import {
  AbilityGroup,
  CatalogItemDTO,
  splitByAttunement,
  WeaponStatsDTO,
} from "@/types/InventoryTypes";
import { ACTION_TYPE_LABELS, formatAttackDetails } from "./itemFormat";

interface ItemAbilitiesViewProps {
  item: CatalogItemDTO;
  // Only set inside a character's inventory; false dims the attuned group.
  attuned?: boolean;
  lookups: EffectLookups;
}

// Read-only list of an item's actions and passives for players.
export default function ItemAbilitiesView({ item, attuned, lookups }: ItemAbilitiesViewProps) {
  const groups = splitByAttunement(item);
  const hasAlways = groups.always.actions.length + groups.always.passives.length > 0;
  const hasAttuned = groups.attuned.actions.length + groups.attuned.passives.length > 0;
  if (!hasAlways && !hasAttuned) return null;
  const inactive = attuned === false;

  return (
    <div className="flex flex-col gap-3">
      {hasAlways && (
        <AbilityGroupView title="Always" group={groups.always} weapon={item.weapon} lookups={lookups} />
      )}
      {hasAttuned && (
        <AbilityGroupView
          title="When attuned"
          note={inactive ? "(inactive — not attuned)" : undefined}
          inactive={inactive}
          group={groups.attuned}
          weapon={item.weapon}
          lookups={lookups}
        />
      )}
    </div>
  );
}

interface AbilityGroupViewProps {
  title: string;
  note?: string;
  inactive?: boolean;
  group: AbilityGroup;
  weapon: WeaponStatsDTO | null;
  lookups: EffectLookups;
}

function AbilityGroupView({ title, note, inactive, group, weapon, lookups }: AbilityGroupViewProps) {
  const ids = new Set(group.actions.map((a) => a.id));
  const topLevel = group.actions.filter(
    (a) => a.parentActionId === null || !ids.has(a.parentActionId),
  );

  return (
    <section aria-label={title} className={cn(inactive && "opacity-50")}>
      <h4 className="text-xs uppercase tracking-wide text-gray-500">
        {title}
        {note && <span className="ml-2 normal-case">{note}</span>}
      </h4>
      {topLevel.map((action) => (
        <div key={action.id}>
          <ActionLine action={action} weapon={weapon} />
          {group.actions
            .filter((a) => a.parentActionId === action.id)
            .map((sub) => (
              <ActionLine key={sub.id} action={sub} weapon={weapon} indent />
            ))}
        </div>
      ))}
      {group.passives.map((passive) => (
        <div key={passive.id} className="mt-1">
          <p className="text-sm text-[#EDEDED]">{passive.name}</p>
          <p className="whitespace-pre-line text-xs text-gray-500">{passive.description}</p>
          {passive.effects.length > 0 && (
            <ul className="pl-4">
              {passive.effects.map((effect) => (
                // Effect ids are only unique per subtype table.
                <li key={`${effect.effectType}-${effect.id}`} className="text-xs text-gray-400">
                  {summarizeEffect(effect, lookups)}
                </li>
              ))}
            </ul>
          )}
        </div>
      ))}
    </section>
  );
}

interface ActionLineProps {
  action: ActionDTO;
  weapon: WeaponStatsDTO | null;
  indent?: boolean;
}

function ActionLine({ action, weapon, indent }: ActionLineProps) {
  return (
    <div className={cn("mt-1", indent && "pl-4")}>
      <p className="text-sm text-gray-300">
        {`${ACTION_TYPE_LABELS[action.actionType]} — ${action.name}`}
        {action.weaponAttack && <span className="ml-2 text-xs text-red-400">Weapon attack</span>}
      </p>
      <p className="whitespace-pre-line text-xs text-gray-500">{action.description}</p>
      {action.isAttack && (
        <p className="text-xs text-gray-500">
          {formatAttackDetails(action, action.weaponAttack ? weapon : null)}
        </p>
      )}
    </div>
  );
}
