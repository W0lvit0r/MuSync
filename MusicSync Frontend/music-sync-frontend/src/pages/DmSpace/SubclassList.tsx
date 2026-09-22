import { cn } from "@/lib/utils";
import { SubclassGroupDTO } from "@/types/ClassesTypes";

export interface SubclassSelection {
  groupClassId: number;
  subclassId: number;
}

export interface SubclassListProps {
  groups: SubclassGroupDTO[];
  // Keyed by group too: the same subclass can sit in two groups.
  selected: SubclassSelection | null;
  onSelect: (groupClassId: number, subclassId: number) => void;
  onCreate: () => void;
  // Set only while the list is filtered to one class (?classId=).
  onShowAll?: () => void;
}

export default function SubclassList({
  groups,
  selected,
  onSelect,
  onCreate,
  onShowAll,
}: SubclassListProps) {
  return (
    <div className="w-72 shrink-0 border-r border-[#1E1E1E] py-4">
      <button
        onClick={onCreate}
        disabled={groups.length === 0}
        className="mb-3 w-full px-4 py-2 text-left text-sm tracking-wide text-gray-400 transition hover:bg-[#161616] hover:text-gray-300 disabled:cursor-not-allowed disabled:opacity-40"
      >
        + Create Subclass
      </button>

      {onShowAll && (
        <button
          onClick={onShowAll}
          className="mb-3 px-4 text-xs tracking-wide text-gray-500 underline transition hover:text-gray-300"
        >
          Show all classes
        </button>
      )}

      {groups.length === 0 ? (
        <p className="px-4 text-xs tracking-wide text-gray-500">
          No class has a Subclass Selection feature yet. Add one to a class in Classes.
        </p>
      ) : (
        groups.map((group) => (
          <section key={group.classId} className="mb-4">
            <h2 className="px-4 pb-2 text-xs uppercase tracking-widest text-gray-500">
              {`${group.className} · ${group.selectionFeatureName} (level ${group.selectionLevel})`}
            </h2>
            {group.subclasses.map((subclass) => {
              const isSelected =
                selected?.groupClassId === group.classId &&
                selected.subclassId === subclass.id;
              return (
                <button
                  key={subclass.id}
                  onClick={() => onSelect(group.classId, subclass.id)}
                  data-selected={isSelected}
                  className={cn(
                    "flex w-full items-center gap-2 px-4 py-2 text-left text-sm tracking-wide transition",
                    isSelected
                      ? "bg-[#1E1E1E] text-[#EDEDED]"
                      : "text-gray-500 hover:bg-[#161616] hover:text-gray-300",
                  )}
                >
                  <span className="flex-1 truncate">{subclass.name}</span>
                  {subclass.inherited && (
                    <span className="border border-[#2A2A2A] px-1.5 text-[10px] tracking-wide text-gray-500">
                      inherited
                    </span>
                  )}
                  {subclass.campaignId === null && (
                    <span className="border border-[#2A2A2A] px-1.5 text-[10px] tracking-wide text-gray-500">
                      SRD
                    </span>
                  )}
                </button>
              );
            })}
          </section>
        ))
      )}
    </div>
  );
}
