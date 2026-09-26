import {
  formatActionRange,
  formatDamages,
  formatModifier,
  formatVersatile,
} from "@/pages/Inventory/itemFormat";
import { CharacterActionDTO, WEAPON_MASTERY_LABELS, WeaponStatsDTO } from "@/types/InventoryTypes";

const DASH = "—";

interface AttackRowProps {
  row: CharacterActionDTO;
  // The weapon behind this attack, from the inventory entry -- looked up by
  // the caller, since AttackRow doesn't own entriesById. null when the
  // entry can't be resolved (e.g. it no longer exists).
  weapon: WeaponStatsDTO | null;
  // E2 sheet-parity Task 9: the class-entry (or total character) level a
  // scaling row or LEVEL-value-source damage row resolves against --
  // ActionSegment computes it (levelBasisFor needs classes/totalLevel,
  // neither of which this component owns) and hands it down. Optional so
  // existing call sites/tests that don't care about scaling keep compiling;
  // an omitted levelBasis renders every damage row at its unscaled base,
  // same as before this task.
  levelBasis?: number;
}

// A placeholder for the real icon this epic doesn't draw yet -- fixed size,
// no artwork.
function IconPlaceholder() {
  return (
    <div
      aria-hidden="true"
      data-testid="attack-icon-placeholder"
      className="size-6 shrink-0 rounded border border-[#2A2A2A] bg-[#1E1E1E]"
    />
  );
}

// One weapon attack: icon, name, mastery, range, to-hit, up to two damage
// rolls, and -- for a versatile weapon -- a second line naming its
// two-handed damage. The backend caps an attack's damages at two
// (CatalogItemValidator), so formatDamages's output is already the right
// shape -- no truncation here.
export default function AttackRow({ row, weapon, levelBasis }: AttackRowProps) {
  const { action } = row;
  const mastery = weapon?.mastery ? WEAPON_MASTERY_LABELS[weapon.mastery] : DASH;
  const range = formatActionRange(action, weapon) ?? DASH;
  // Stored only, not applied to any roll yet -- shown raw, no ability +
  // proficiency arithmetic here (that belongs server-side).
  const toHit = action.attackModifier === null ? DASH : formatModifier(action.attackModifier);
  const damages = formatDamages(action.damages, levelBasis);
  // Versatile damage lives on the item, not the action -- old
  // CharacterActionsPanel showed it as a second line under the damages;
  // matching that here so replacing the panel doesn't drop it.
  const versatile = weapon ? formatVersatile(weapon) : null;

  return (
    <div
      data-testid="attack-row"
      className="flex items-center gap-3 rounded bg-[#151515] px-3 py-2 text-[#EDEDED]"
    >
      <IconPlaceholder />
      <span className="flex-1 truncate text-sm" data-testid="attack-name">
        {action.name}
      </span>
      <span className="w-16 shrink-0 text-xs text-gray-400" data-testid="attack-mastery">
        {mastery}
      </span>
      {/* Thrown weapons (dagger, handaxe) format as "5 ft · thrown 20/60 ft",
          which wraps to two lines at this width and grows the row taller
          than its neighbours. Truncate with the full value in a title
          tooltip -- same treatment NoteTreeNode and TeamUpParticipantRow
          give a name column that can outgrow its fixed width. */}
      <span
        className="w-28 shrink-0 truncate text-xs text-gray-400"
        title={range}
        data-testid="attack-range"
      >
        {range}
      </span>
      <span className="w-10 shrink-0 text-xs text-gray-300" data-testid="attack-tohit">
        {toHit}
      </span>
      <span className="w-40 shrink-0 text-xs text-gray-300" data-testid="attack-damages">
        {damages}
        {versatile && (
          <span className="block text-gray-500" data-testid="attack-versatile">
            {`Versatile ${versatile}`}
          </span>
        )}
      </span>
    </div>
  );
}
