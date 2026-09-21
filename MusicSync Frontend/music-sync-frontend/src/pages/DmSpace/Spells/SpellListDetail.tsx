import { X } from "lucide-react";
import { ClassOption } from "@/hooks/useSpellLists";
import { SpellListDraftChanges, UseSpellListDraftResult } from "@/hooks/useSpellListDraft";
import { UseSpellSearchResult } from "@/hooks/useSpellSearch";
import { SpellListDTO } from "@/types/SpellsTypes";
import SpellSearchPanel from "./SpellSearchPanel";

export interface SpellListDetailProps {
  list: SpellListDTO;
  classOptions: ClassOption[];
  draft: UseSpellListDraftResult;
  search: UseSpellSearchResult;
  onSaveContents: (changes: SpellListDraftChanges) => Promise<void>;
}

const sectionTitleClass = "text-xs uppercase tracking-widest text-gray-500";
const smallButtonClass =
  "border border-[#2A2A2A] bg-[#111111] px-2 py-0.5 text-xs text-gray-300 transition hover:bg-[#1A1A1A] disabled:cursor-not-allowed disabled:opacity-40";
const barButtonClass =
  "border border-[#2A2A2A] px-4 py-2 text-sm transition disabled:cursor-not-allowed disabled:opacity-40";

export default function SpellListDetail({
  list,
  classOptions,
  draft,
  search,
  onSaveContents,
}: SpellListDetailProps) {
  const sortedSpells = [...draft.spells].sort((a, b) => a.name.localeCompare(b.name));
  const inList = new Set(draft.spells.map((s) => s.id));
  const srdClasses = classOptions.filter((c) => c.global);
  const campaignClasses = classOptions.filter((c) => !c.global);

  return (
    <div className="flex h-full flex-col">
      <div className="flex-1 space-y-6 px-8 py-6">
        <h2 className="text-xl tracking-wide text-[#EDEDED]">{list.name}</h2>

        <section>
          <h3 className={sectionTitleClass}>Classes</h3>
          {classOptions.length === 0 ? (
            <p className="mt-2 text-sm text-gray-500">No classes yet.</p>
          ) : (
            <div className="mt-2 space-y-3">
              {srdClasses.length > 0 && (
                <div>
                  <p className="text-xs text-gray-500">SRD classes</p>
                  <div className="mt-1 flex flex-wrap gap-4">
                    {srdClasses.map((cls) => (
                      <label key={cls.id} className="flex items-center gap-2 text-sm text-gray-300">
                        <input
                          type="checkbox"
                          checked={draft.classIds.has(cls.id)}
                          onChange={() => draft.toggleClass(cls.id)}
                          disabled={draft.saving}
                        />
                        {cls.name}
                      </label>
                    ))}
                  </div>
                </div>
              )}
              {campaignClasses.length > 0 && (
                <div>
                  <p className="text-xs text-gray-500">Campaign classes</p>
                  <div className="mt-1 flex flex-wrap gap-4">
                    {campaignClasses.map((cls) => (
                      <label key={cls.id} className="flex items-center gap-2 text-sm text-gray-300">
                        <input
                          type="checkbox"
                          checked={draft.classIds.has(cls.id)}
                          onChange={() => draft.toggleClass(cls.id)}
                          disabled={draft.saving}
                        />
                        {cls.name}
                      </label>
                    ))}
                  </div>
                </div>
              )}
            </div>
          )}
        </section>

        <section>
          <h3 className={sectionTitleClass}>Spells in this list ({draft.spells.length})</h3>
          {sortedSpells.length === 0 ? (
            <p className="mt-2 text-sm text-gray-500">No spells yet.</p>
          ) : (
            <ul className="mt-2 flex max-w-xl flex-col">
              {sortedSpells.map((spell) => (
                <li
                  key={spell.id}
                  className="flex items-center justify-between border-b border-[#1E1E1E] py-1.5 text-sm text-gray-300"
                >
                  <span>{spell.name}</span>
                  <button
                    aria-label={`Remove ${spell.name}`}
                    onClick={() => draft.removeSpell(spell.id)}
                    disabled={draft.saving}
                    className="text-gray-500 transition hover:text-red-400 disabled:cursor-not-allowed disabled:opacity-40"
                  >
                    <X className="size-3" />
                  </button>
                </li>
              ))}
            </ul>
          )}
        </section>

        <section>
          <h3 className={sectionTitleClass}>Add spells</h3>
          <div className="-mx-4 mt-2 max-w-xl">
            <SpellSearchPanel
              search={search}
              renderRowAction={(spell) =>
                inList.has(spell.id) ? (
                  <button disabled className={smallButtonClass}>
                    Added
                  </button>
                ) : (
                  <button
                    aria-label={`Add ${spell.name}`}
                    onClick={() => draft.addSpell({ id: spell.id, name: spell.name })}
                    disabled={draft.saving}
                    className={smallButtonClass}
                  >
                    Add
                  </button>
                )
              }
            />
          </div>
        </section>
      </div>

      {draft.isDirty && (
        <div className="sticky bottom-0 flex items-center gap-3 border-t border-[#1E1E1E] bg-[#0B0B0B] px-8 py-3">
          <span className="text-sm text-gray-400">Unsaved changes</span>
          {draft.saveError && <span className="text-xs text-red-500">{draft.saveError}</span>}
          <div className="ml-auto flex gap-3">
            <button
              onClick={draft.discard}
              disabled={draft.saving}
              className={`${barButtonClass} bg-[#111111] text-gray-400 hover:bg-[#1A1A1A]`}
            >
              Discard
            </button>
            <button
              onClick={() => draft.save(onSaveContents)}
              disabled={draft.saving}
              className={`${barButtonClass} bg-[#151515] text-[#EDEDED] hover:bg-[#1E1E1E]`}
            >
              {draft.saving ? "Saving..." : "Save"}
            </button>
          </div>
        </div>
      )}
    </div>
  );
}
