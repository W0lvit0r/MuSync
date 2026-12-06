import { cn } from "@/lib/utils";
import type {
  CatalogSkill, CatalogSpell, CharacterCatalog, CharacterDraft, DraftFieldError, FeatDraft, PickDraft,
} from "@/types/CharacterEditorTypes";
import type { ProficiencyLabelsDTO, SizeEnum } from "@/types/CharacterSheetTypes";
import type { FeatContext } from "./feats";
import type { OpenChoice } from "./picks";
import type { DraftUpdate } from "@/hooks/useCharacterDraft";

// Shared bits of the editor tabs: CreateSpeciesModal's label/input look,
// plus the red error state (border, aria-invalid, message below).

export const LABEL_CLASS = "block text-xs tracking-wide text-gray-500";

export function inputClass(error: string | undefined): string {
  return cn(
    "mt-1 w-full border bg-[#111111] px-2 py-1 text-sm text-[#EDEDED] focus:outline-none",
    error ? "border-red-500" : "border-[#2A2A2A]",
  );
}

// Spread onto an input/select: marks it invalid and links its message.
export function invalidProps(id: string, error: string | undefined) {
  return error ? { "aria-invalid": true as const, "aria-describedby": `${id}-error` } : {};
}

export function FieldError({ id, error }: { id: string; error: string | undefined }) {
  if (!error) return null;
  return (
    <p id={`${id}-error`} className="mt-1 text-xs text-red-500">
      {error}
    </p>
  );
}

// Props every editor tab receives from the shell. Tasks 8/9 narrow
// `onChange` to the slice of the draft their tab owns.
export interface EditorTabProps<Change = DraftUpdate> {
  draft: CharacterDraft;
  errors: DraftFieldError[];
  onChange: (change: Change) => void;
}

// Size patch for the Species tab (Task 9).
export interface SpeciesPatch {
  speciesId?: number | null;
  size?: SizeEnum | null;
}

// What the pick blocks of the Class and Species tabs need: the draft's open
// choices and picks, the lookups for skills and proficiency values, and the
// way back into the draft.
export interface PickContext {
  open: OpenChoice[];
  picks: PickDraft[];
  skills: CatalogSkill[];
  labels: ProficiencyLabelsDTO | null;
  // B3a: the member spell list; null when it could not be loaded.
  spells: CatalogSpell[] | null;
  proficient: (exceptFeatureId: number) => Set<number>;
  errors: DraftFieldError[];
  onChange: (picks: PickDraft[]) => void;
  // B2b: what the feat picker of a FEAT choice needs.
  feats: {
    draft: CharacterDraft;
    catalog: CharacterCatalog;
    context: FeatContext;
    onChange: (feats: FeatDraft[]) => void;
    onOpenFeatsTab: () => void;
  };
}
