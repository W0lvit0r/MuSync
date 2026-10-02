import type { CatalogSpecies, CharacterCatalog } from "@/types/CharacterEditorTypes";
import type { SizeEnum } from "@/types/CharacterSheetTypes";
import { errorFor } from "./validateDraft";
import { FieldError, EditorTabProps, PickContext, inputClass, invalidProps, LABEL_CLASS, SpeciesPatch } from "./editorFields";
import FeatureList from "./FeatureList";

export interface SpeciesTabProps extends EditorTabProps<SpeciesPatch> {
  catalog: CharacterCatalog;
  totalLevel: number;
  pickContext: PickContext;
}

const BUTTON_CLASS = "border border-[#2A2A2A] bg-[#111111] px-3 py-1 text-sm text-[#EDEDED] hover:bg-[#1A1A1A]";

const SIZE_LABELS: Record<SizeEnum, string> = {
  TINY: "Tiny",
  SMALL: "Small",
  MEDIUM: "Medium",
  LARGE: "Large",
  HUGE: "Huge",
  GARGANTUAN: "Gargantuan",
};

function SpeciesButton({ species, onPick }: { species: CatalogSpecies; onPick: (s: CatalogSpecies) => void }) {
  return (
    <button type="button" onClick={() => onPick(species)} className={BUTTON_CLASS}>
      {species.name}
      {species.homebrew && <span className="ml-2 text-xs text-gray-500">Homebrew</span>}
    </button>
  );
}

export default function SpeciesTab({ draft, catalog, errors, totalLevel, pickContext, onChange }: SpeciesTabProps) {
  const speciesError = errorFor(errors, "speciesId");
  const sizeError = errorFor(errors, "size");
  const chosen = draft.speciesId != null ? catalog.species.find((s) => s.id === draft.speciesId) : undefined;

  const pick = (s: CatalogSpecies) =>
    onChange({ speciesId: s.id, size: s.sizes.length === 1 ? s.sizes[0] : null });

  if (chosen) {
    const sizeId = "species-size";
    return (
      <div>
        <div className="flex flex-wrap items-center gap-3">
          <span className="font-medium text-[#EDEDED]">{chosen.name}</span>
          {chosen.homebrew && <span className="text-xs text-gray-500">Homebrew</span>}
          <button
            type="button"
            onClick={() => onChange({ speciesId: null, size: null })}
            className={`ml-auto ${BUTTON_CLASS}`}
          >
            Change
          </button>
        </div>
        <FieldError id="speciesId" error={speciesError} />

        {chosen.sizes.length > 1 && (
          <div className="mt-3">
            <label htmlFor={sizeId} className={LABEL_CLASS}>
              Size
            </label>
            <select
              id={sizeId}
              value={draft.size ?? ""}
              onChange={(e) => onChange({ size: e.target.value === "" ? null : (e.target.value as SizeEnum) })}
              className={inputClass(sizeError)}
              {...invalidProps(sizeId, sizeError)}
            >
              <option value="">Choose a size</option>
              {chosen.sizes.map((s) => (
                <option key={s} value={s}>
                  {SIZE_LABELS[s]}
                </option>
              ))}
            </select>
          </div>
        )}
        <FieldError id={sizeId} error={sizeError} />

        <FeatureList features={chosen.features} upToLevel={totalLevel} pickContext={pickContext} />
      </div>
    );
  }

  const parents = catalog.species.filter((s) => s.parentId == null && !s.selectable);
  const topLevel = catalog.species.filter((s) => s.parentId == null && s.selectable);

  return (
    <div>
      <FieldError id="speciesId" error={speciesError} />
      <p className={LABEL_CLASS}>Choose a species</p>

      <ul className="mt-2 space-y-4">
        {parents.map((p) => (
          <li key={p.id}>
            <p className="text-sm font-medium text-[#EDEDED]">{p.name}</p>
            <ul className="mt-2 flex flex-wrap gap-2">
              {catalog.species
                .filter((s) => s.parentId === p.id && s.selectable)
                .map((s) => (
                  <li key={s.id}>
                    <SpeciesButton species={s} onPick={pick} />
                  </li>
                ))}
            </ul>
          </li>
        ))}
        {topLevel.length > 0 && (
          <li>
            <ul className="flex flex-wrap gap-2">
              {topLevel.map((s) => (
                <li key={s.id}>
                  <SpeciesButton species={s} onPick={pick} />
                </li>
              ))}
            </ul>
          </li>
        )}
      </ul>
    </div>
  );
}
