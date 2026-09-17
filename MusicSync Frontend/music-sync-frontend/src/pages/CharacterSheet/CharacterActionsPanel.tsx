import { RefreshCw } from "lucide-react";
import { useCharacterActions } from "@/hooks/useCharacterActions";
import { cn } from "@/lib/utils";
import {
  ACTION_TYPE_LABELS,
  formatActionRange,
  formatAttackDetails,
  formatDamages,
  formatModifier,
  formatVersatile,
} from "@/pages/Inventory/itemFormat";
import { CharacterActionDTO, InventoryItemDTO } from "@/types/InventoryTypes";

interface CharacterActionsPanelProps {
  campaignId: number;
  characterId: number;
}

// Actions the character gets from items (route 18). No ToHit or damage
// totals yet -- the stored attack modifier is shown as-is.
export default function CharacterActionsPanel({
  campaignId,
  characterId,
}: CharacterActionsPanelProps) {
  const { actions, entriesById, loading, error, reload } = useCharacterActions(
    campaignId,
    characterId,
  );
  const weaponAttacks = actions.filter((row) => row.action.weaponAttack);
  const others = actions.filter((row) => !row.action.weaponAttack);

  return (
    <section
      aria-label="Actions"
      className="flex w-full max-w-2xl flex-col gap-3 border border-[#1E1E1E] bg-[#111111] p-4"
    >
      <div className="flex items-center justify-between">
        <h2 className="text-lg tracking-wide">Actions</h2>
        <button
          aria-label="Refresh actions"
          onClick={() => reload()}
          disabled={loading}
          className="text-gray-500 transition hover:text-[#EDEDED] disabled:opacity-40"
        >
          <RefreshCw className="size-4" />
        </button>
      </div>

      {error ? (
        <p className="text-sm text-red-500">{error}</p>
      ) : loading && actions.length === 0 ? (
        <p className="text-sm text-gray-500">Loading actions...</p>
      ) : actions.length === 0 ? (
        <p className="text-sm text-gray-500">No actions from items yet.</p>
      ) : (
        <>
          {weaponAttacks.length > 0 && (
            <WeaponAttackTable rows={weaponAttacks} entriesById={entriesById} />
          )}
          {others.length > 0 && <OtherActions rows={others} />}
        </>
      )}
    </section>
  );
}

interface WeaponAttackTableProps {
  rows: CharacterActionDTO[];
  entriesById: Map<number, InventoryItemDTO>;
}

function WeaponAttackTable({ rows, entriesById }: WeaponAttackTableProps) {
  const cell = "py-1 pr-3";
  return (
    <div>
      <h3 className="mb-1 text-xs uppercase tracking-wide text-gray-500">Weapon Attacks</h3>
      <table className="w-full text-left text-sm">
        <thead className="text-xs text-gray-500">
          <tr>
            <th className={cn(cell, "font-normal")}>Name</th>
            <th className={cn(cell, "font-normal")}>Ability</th>
            <th className={cn(cell, "font-normal")}>Mod</th>
            <th className={cn(cell, "font-normal")}>Range</th>
            <th className="py-1 font-normal">Damage</th>
          </tr>
        </thead>
        <tbody>
          {rows.map((row) => {
            // Versatile damage and throwing range only live on the item.
            const weapon = entriesById.get(row.inventoryEntryId)?.catalogItem.weapon ?? null;
            const versatile = weapon ? formatVersatile(weapon) : null;
            const { action } = row;
            return (
              <tr
                key={`${row.inventoryEntryId}-${action.id}`}
                className="border-t border-[#1E1E1E] align-top"
              >
                <td className={cn(cell, "text-[#EDEDED]")}>{row.itemName}</td>
                <td className={cn(cell, "text-gray-300")}>{action.mainAbility ?? "—"}</td>
                <td className={cn(cell, "text-gray-300")}>
                  <span title="Stored only — not applied to rolls yet">
                    {formatModifier(action.attackModifier ?? 0)}
                  </span>
                </td>
                <td className={cn(cell, "text-gray-300")}>
                  {formatActionRange(action, weapon) ?? "—"}
                </td>
                <td className="py-1 text-gray-300">
                  {formatDamages(action.damages)}
                  {versatile && (
                    <span className="block text-xs text-gray-500">{`Versatile ${versatile}`}</span>
                  )}
                </td>
              </tr>
            );
          })}
        </tbody>
      </table>
    </div>
  );
}

function rowKey(entryId: number, actionId: number): string {
  return `${entryId}-${actionId}`;
}

function OtherActions({ rows }: { rows: CharacterActionDTO[] }) {
  // Sub-actions are nested under their parent from the same inventory entry.
  const present = new Set(rows.map((r) => rowKey(r.inventoryEntryId, r.action.id)));
  const topLevel = rows.filter(
    (r) =>
      r.action.parentActionId === null ||
      !present.has(rowKey(r.inventoryEntryId, r.action.parentActionId)),
  );

  return (
    <section aria-label="Other Actions">
      <h3 className="mb-1 text-xs uppercase tracking-wide text-gray-500">Other Actions</h3>
      {topLevel.map((row) => (
        <div key={rowKey(row.inventoryEntryId, row.action.id)}>
          <OtherActionRow row={row} />
          {rows
            .filter(
              (r) =>
                r.inventoryEntryId === row.inventoryEntryId &&
                r.action.parentActionId === row.action.id,
            )
            .map((sub) => (
              <OtherActionRow key={rowKey(sub.inventoryEntryId, sub.action.id)} row={sub} indent />
            ))}
        </div>
      ))}
    </section>
  );
}

function OtherActionRow({ row, indent }: { row: CharacterActionDTO; indent?: boolean }) {
  const { action } = row;
  return (
    <div className={cn("py-1", indent && "pl-6")}>
      <p className="text-sm text-gray-300">
        <span>{`${ACTION_TYPE_LABELS[action.actionType]} — ${action.description}`}</span>
        <span className="ml-2 text-xs text-gray-500">{`from ${row.itemName}`}</span>
      </p>
      {action.isAttack && <p className="text-xs text-gray-500">{formatAttackDetails(action)}</p>}
    </div>
  );
}
