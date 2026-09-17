import { cn } from "@/lib/utils";
import {
  characterLabel,
  InventoryCharacterDTO,
  InventorySelection,
  selectionKey,
} from "@/types/InventoryTypes";

interface InventorySidebarProps {
  characters: InventoryCharacterDTO[];
  selection: InventorySelection | null;
  onSelect: (next: InventorySelection) => void;
  showCatalog: boolean;
  emptyCharactersText: string;
}

export default function InventorySidebar({
  characters,
  selection,
  onSelect,
  showCatalog,
  emptyCharactersText,
}: InventorySidebarProps) {
  const activeKey = selectionKey(selection);

  function entry(label: string, next: InventorySelection) {
    const key = selectionKey(next);
    const active = key === activeKey;
    return (
      <button
        key={key}
        onClick={() => onSelect(next)}
        aria-current={active ? "true" : undefined}
        className={cn(
          "block w-full px-6 py-2 text-left text-sm tracking-wide transition",
          active
            ? "bg-[#1E1E1E] text-[#EDEDED]"
            : "text-gray-500 hover:bg-[#161616] hover:text-gray-300",
        )}
      >
        {label}
      </button>
    );
  }

  return (
    <nav aria-label="Inventories" className="w-56 shrink-0 border-r border-[#1E1E1E] py-4">
      <p className="px-6 pb-1 text-xs uppercase tracking-wide text-gray-600">Characters</p>
      {characters.length === 0 ? (
        <p className="px-6 py-2 text-xs text-gray-500">{emptyCharactersText}</p>
      ) : (
        characters.map((c) =>
          entry(characterLabel(c), { kind: "character", characterId: c.characterId }),
        )
      )}
      <div className="mt-4 border-t border-[#1E1E1E] pt-4">
        {entry("Party Inventory", { kind: "party" })}
        {showCatalog && entry("Item Catalog", { kind: "catalog" })}
      </div>
    </nav>
  );
}
