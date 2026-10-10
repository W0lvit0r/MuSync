import { useMemo } from "react";
import { spellsById } from "./spells";
import type {
  CatalogSpell, CharacterDraft, ClassEntryDraft, DraftFieldError,
} from "@/types/CharacterEditorTypes";
import type { SpellDetails } from "@/hooks/useSpellDetail";
import type { SpellBlock } from "./classSpells";
import ClassSpellBlock from "./ClassSpellBlock";

const LOAD_FAILED = "Could not load the spell list. Reload the page to choose spells.";

// Character creation B3b: one block per class entry that chooses spells. A
// change is reported as the draft's whole class list with that entry's
// `spellIds` replaced; nothing here changes the list by itself (T9).
export default function SpellsTab({
  draft, blocks, spells, chosenElsewhere, errors, details, onChange,
}: {
  draft: CharacterDraft;
  blocks: SpellBlock[];
  // The member spell list; null when it could not be loaded.
  spells: CatalogSpell[] | null;
  chosenElsewhere: Record<number, string>;
  errors: DraftFieldError[];
  details: SpellDetails;
  onChange: (classes: ClassEntryDraft[]) => void;
}) {
  const entries = draft.classes;
  const spellMap = useMemo(() => spellsById(spells), [spells]);

  return (
    <div className="max-w-5xl space-y-4">
      {spells === null && <p className="text-xs text-red-500">{LOAD_FAILED}</p>}
      {blocks.map((block) => (
        <ClassSpellBlock
          // An imported character can carry a class twice until the player
          // removes one: the class id alone is not a key.
          key={`${block.classId}-${block.index}`}
          block={block}
          blocks={blocks}
          spells={spells}
          spellMap={spellMap}
          chosenElsewhere={chosenElsewhere}
          level={entries[block.index]?.level ?? 0}
          errors={errors}
          details={details}
          onChange={(spellIds) => onChange(
            entries.map((entry, index) => (index === block.index ? { ...entry, spellIds } : entry)),
          )}
        />
      ))}
    </div>
  );
}
