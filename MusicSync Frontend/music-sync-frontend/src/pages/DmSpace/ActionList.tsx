import { Lock, Pencil, Trash2 } from "lucide-react";
import { ActionDTO } from "@/types/ClassesTypes";

export interface ActionListProps {
  actions: ActionDTO[];
  emptyText?: string;
  onEdit: (action: ActionDTO) => void;
  onDelete: (action: ActionDTO) => void;
  // Rows for which this returns a hint are shown locked, without edit/delete.
  readOnlyHint?: (action: ActionDTO) => string | null;
  // Hides every edit/delete control (a global SRD class's feature).
  readOnly?: boolean;
}

// Top-level actions with their sub-actions indented below. A sub-action whose
// parent isn't in `actions` (e.g. it sits in another item section) is shown
// at the top level so it never disappears.
export default function ActionList({
  actions,
  emptyText = "No actions yet.",
  onEdit,
  onDelete,
  readOnlyHint,
  readOnly = false,
}: ActionListProps) {
  if (actions.length === 0) {
    return <p className="py-1 text-xs text-gray-600">{emptyText}</p>;
  }
  const ids = new Set(actions.map((a) => a.id));
  const topLevel = actions.filter(
    (a) => a.parentActionId === null || !ids.has(a.parentActionId),
  );

  function row(action: ActionDTO, indent: boolean) {
    return (
      <ActionRow
        key={action.id}
        action={action}
        indent={indent}
        hint={readOnlyHint?.(action) ?? null}
        readOnly={readOnly}
        onEdit={() => onEdit(action)}
        onDelete={() => onDelete(action)}
      />
    );
  }

  return (
    <>
      {topLevel.map((top) => (
        <div key={top.id}>
          {row(top, false)}
          {actions.filter((a) => a.parentActionId === top.id).map((sub) => row(sub, true))}
        </div>
      ))}
    </>
  );
}

interface ActionRowProps {
  action: ActionDTO;
  indent: boolean;
  hint: string | null;
  readOnly: boolean;
  onEdit: () => void;
  onDelete: () => void;
}

function ActionRow({ action, indent, hint, readOnly, onEdit, onDelete }: ActionRowProps) {
  return (
    <div className={indent ? "py-1 pl-6" : "py-1"}>
      <div className="group flex items-center gap-2 text-sm text-gray-300">
        <span className="flex-1">{`${action.actionType} — ${action.name}`}</span>
        {action.isAttack && <span className="text-xs text-red-400">ATK</span>}
        {hint !== null ? (
          <span aria-label={`${action.name} is read-only`} title={hint}>
            <Lock className="size-3 shrink-0 text-gray-500" />
          </span>
        ) : readOnly ? null : (
          <>
            <button
              aria-label={`Edit action ${action.name}`}
              onClick={onEdit}
              className="hidden shrink-0 group-hover:block"
            >
              <Pencil className="size-3 text-gray-400 hover:text-[#EDEDED]" />
            </button>
            <button
              aria-label={`Delete action ${action.name}`}
              onClick={onDelete}
              className="hidden shrink-0 group-hover:block"
            >
              <Trash2 className="size-3 text-gray-400 hover:text-red-400" />
            </button>
          </>
        )}
      </div>
      <p className="whitespace-pre-line text-xs text-gray-500">{action.description}</p>
      {hint !== null && <p className="text-xs text-gray-600">{hint}</p>}
    </div>
  );
}
