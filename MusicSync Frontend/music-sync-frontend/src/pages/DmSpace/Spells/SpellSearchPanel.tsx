import { ReactNode } from "react";
import { cn } from "@/lib/utils";
import { UseSpellSearchResult } from "@/hooks/useSpellSearch";
import {
  SPELL_LEVELS,
  SPELL_SCHOOLS,
  SPELL_SCHOOL_LABELS,
  SpellDTO,
  SpellSchool,
  formatSpellLevel,
  isHomebrew,
} from "@/types/SpellsTypes";
import HomebrewBadge from "./HomebrewBadge";

export interface SpellSearchPanelProps {
  search: UseSpellSearchResult;
  selectedSpellId?: number | null;
  onSelect?: (spell: SpellDTO) => void;
  renderRowAction?: (spell: SpellDTO) => ReactNode;
}

const inputClass =
  "border border-[#2A2A2A] bg-[#111111] px-2 py-1 text-sm text-[#EDEDED] focus:outline-none";
const pagerButtonClass =
  "border border-[#2A2A2A] bg-[#111111] px-2 py-1 transition hover:bg-[#1A1A1A] disabled:cursor-not-allowed disabled:opacity-40";

export default function SpellSearchPanel({
  search,
  selectedSpellId = null,
  onSelect,
  renderRowAction,
}: SpellSearchPanelProps) {
  const { filters, setFilters, result, loading, error, page, setPage } = search;
  const spells = result?.content ?? [];
  const totalPages = result?.totalPages ?? 0;

  function renderResults() {
    if (error) {
      return <p className="px-4 text-xs text-red-500">{error}</p>;
    }
    if (!result && loading) {
      return <p className="px-4 text-sm text-gray-600">Loading spells...</p>;
    }
    if (spells.length === 0) {
      return <p className="px-4 text-sm text-gray-500">No spells match.</p>;
    }
    return (
      <ul className={cn("flex flex-col", loading && "opacity-60")}>
        {spells.map((spell) => (
          <li
            key={spell.id}
            data-spell-id={spell.id}
            data-selected={spell.id === selectedSpellId}
            onClick={onSelect ? () => onSelect(spell) : undefined}
            className={cn(
              "flex items-center gap-2 px-4 py-2 text-sm tracking-wide transition",
              onSelect && "cursor-pointer",
              spell.id === selectedSpellId
                ? "bg-[#1E1E1E] text-[#EDEDED]"
                : "text-gray-400 hover:bg-[#161616] hover:text-gray-300",
            )}
          >
            <div className="min-w-0 flex-1">
              <div className="flex items-center gap-2">
                <span className="truncate">{spell.name}</span>
                {isHomebrew(spell) && <HomebrewBadge />}
              </div>
              <div className="text-xs text-gray-600">
                {formatSpellLevel(spell.level)} · {SPELL_SCHOOL_LABELS[spell.school]}
              </div>
            </div>
            {renderRowAction && (
              <div onClick={(e) => e.stopPropagation()}>{renderRowAction(spell)}</div>
            )}
          </li>
        ))}
      </ul>
    );
  }

  return (
    <div className="flex flex-col gap-2">
      <div className="flex flex-col gap-2 px-4">
        <input
          type="search"
          aria-label="Search spells by name"
          placeholder="Search spells..."
          value={filters.name}
          onChange={(e) => setFilters({ name: e.target.value })}
          className={inputClass}
        />
        <div className="flex gap-2">
          <select
            aria-label="Filter by level"
            value={filters.level === null ? "" : String(filters.level)}
            onChange={(e) =>
              setFilters({ level: e.target.value === "" ? null : Number(e.target.value) })
            }
            className={cn(inputClass, "min-w-0 flex-1")}
          >
            <option value="">Any level</option>
            {SPELL_LEVELS.map((level) => (
              <option key={level} value={level}>
                {level === 0 ? "Cantrip" : `Level ${level}`}
              </option>
            ))}
          </select>
          <select
            aria-label="Filter by school"
            value={filters.school ?? ""}
            onChange={(e) =>
              setFilters({
                school: e.target.value === "" ? null : (e.target.value as SpellSchool),
              })
            }
            className={cn(inputClass, "min-w-0 flex-1")}
          >
            <option value="">Any school</option>
            {SPELL_SCHOOLS.map((school) => (
              <option key={school} value={school}>
                {SPELL_SCHOOL_LABELS[school]}
              </option>
            ))}
          </select>
        </div>
      </div>

      {renderResults()}

      {!error && result && totalPages > 0 && (
        <div className="flex items-center justify-between gap-2 px-4 text-xs text-gray-500">
          <button
            aria-label="Previous page"
            disabled={page === 0}
            onClick={() => setPage(page - 1)}
            className={pagerButtonClass}
          >
            ‹ Prev
          </button>
          <span>
            Page {page + 1} / {totalPages} · {result.totalElements} spells
          </span>
          <button
            aria-label="Next page"
            disabled={page >= totalPages - 1}
            onClick={() => setPage(page + 1)}
            className={pagerButtonClass}
          >
            Next ›
          </button>
        </div>
      )}
    </div>
  );
}
