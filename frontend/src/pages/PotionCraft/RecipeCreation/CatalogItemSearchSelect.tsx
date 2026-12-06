import { useRef, useState } from "react";
import { CatalogItemDTO } from "@/types/InventoryTypes";

interface CatalogItemSearchSelectProps {
  items: CatalogItemDTO[];
  value: number | null;
  onChange: (id: number | null) => void;
  placeholder?: string;
}

// A type-to-filter combobox for picking a single CatalogItem. Not built on
// <select> because the ingredient/result-item lists can be long and the
// AC asks for "searchable" fields — up to 7 of these appear on one form
// (Recipe Creation), so a full-screen picker modal per field (like
// AddItemToInventoryModal.tsx) would be unwieldy here.
//
// `search` is local, ephemeral input state, seeded once from the initial
// selection and otherwise never synced from `value` by an effect — that
// would fight with the user's own typing every time a selection is cleared
// mid-edit. When the parent needs to hard-reset this field out from under
// the user (e.g. clearing the whole form after a successful submit), it
// does so by changing this component's `key`, forcing a clean remount
// instead.
export default function CatalogItemSearchSelect({
  items,
  value,
  onChange,
  placeholder,
}: CatalogItemSearchSelectProps) {
  const selected = items.find((item) => item.id === value) ?? null;
  const [search, setSearch] = useState(() => selected?.name ?? "");
  const [open, setOpen] = useState(false);
  const containerRef = useRef<HTMLDivElement>(null);

  function handleBlurContainer(e: React.FocusEvent<HTMLDivElement>) {
    if (!e.currentTarget.contains(e.relatedTarget as Node)) {
      setOpen(false);
    }
  }

  const filtered = items.filter((item) =>
    item.name.toLowerCase().includes(search.toLowerCase()),
  );

  function handleInputChange(text: string) {
    setSearch(text);
    setOpen(true);
    if (value !== null) onChange(null);
  }

  function handleSelect(item: CatalogItemDTO) {
    onChange(item.id);
    setSearch(item.name);
    setOpen(false);
  }

  return (
    <div ref={containerRef} onBlur={handleBlurContainer} className="relative">
      <input
        value={search}
        onChange={(e) => handleInputChange(e.target.value)}
        onFocus={() => setOpen(true)}
        placeholder={placeholder ?? "Search..."}
        className="w-full border border-[#2A2A2A] bg-[#0B0B0B] px-2 py-1 text-sm text-[#EDEDED]"
      />
      {open && filtered.length > 0 && (
        <div className="absolute z-10 mt-1 max-h-40 w-full overflow-y-auto border border-black bg-[#111111] shadow-[0_4px_16px_rgba(0,0,0,0.6)]">
          {filtered.map((item) => (
            <button
              key={item.id}
              type="button"
              onClick={() => handleSelect(item)}
              className="block w-full px-2 py-1 text-left text-sm text-[#EDEDED] hover:bg-[#1E1E1E]"
            >
              {item.name}
            </button>
          ))}
        </div>
      )}
    </div>
  );
}
