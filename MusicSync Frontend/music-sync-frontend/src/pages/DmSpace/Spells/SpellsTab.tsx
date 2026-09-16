import { useState } from "react";
import { useSpellSearch } from "@/hooks/useSpellSearch";
import { SpellDTO, SpellRequestDTO } from "@/types/SpellsTypes";
import SpellDetail from "./SpellDetail";
import SpellFormModal from "./SpellFormModal";
import SpellSearchPanel from "./SpellSearchPanel";
import { SpellFormMode } from "./spellForm";

export interface SpellsTabProps {
  campaignId: number;
}

interface ModalState {
  mode: SpellFormMode;
  initial?: SpellDTO;
}

export default function SpellsTab({ campaignId }: SpellsTabProps) {
  const search = useSpellSearch(campaignId);
  const [selected, setSelected] = useState<SpellDTO | null>(null);
  const [modal, setModal] = useState<ModalState | null>(null);

  async function handleSubmit(dto: SpellRequestDTO) {
    if (!modal) return;
    const saved =
      modal.mode === "edit" && modal.initial
        ? await search.updateSpell(modal.initial.id, dto)
        : await search.createSpell(dto);
    setSelected(saved);
  }

  return (
    <div className="flex flex-1">
      <div className="w-96 shrink-0 border-r border-[#1E1E1E] py-4">
        <button
          onClick={() => setModal({ mode: "create" })}
          className="mb-3 w-full px-4 py-2 text-left text-sm tracking-wide text-gray-400 transition hover:bg-[#161616] hover:text-gray-300"
        >
          + New Spell
        </button>
        <SpellSearchPanel
          search={search}
          selectedSpellId={selected?.id ?? null}
          onSelect={setSelected}
        />
      </div>

      <div className="flex-1">
        {selected ? (
          <SpellDetail
            spell={selected}
            onEdit={(spell) => setModal({ mode: "edit", initial: spell })}
            onCopy={(spell) => setModal({ mode: "copy", initial: spell })}
          />
        ) : (
          <p className="px-8 py-6 text-sm text-gray-500">Select a spell to see its details.</p>
        )}
      </div>

      {modal && (
        <SpellFormModal
          mode={modal.mode}
          initial={modal.initial}
          onClose={() => setModal(null)}
          onSubmit={handleSubmit}
        />
      )}
    </div>
  );
}
