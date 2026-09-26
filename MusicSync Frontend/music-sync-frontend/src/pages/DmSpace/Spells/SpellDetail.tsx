import { Fragment } from "react";
import { SPELL_SCHOOL_LABELS, SpellDTO, isHomebrew } from "@/types/SpellsTypes";
import HomebrewBadge from "./HomebrewBadge";
import {
  formatAreaOfEffect,
  formatCastingTime,
  formatComponents,
  formatDuration,
  formatRange,
} from "./spellFormat";

export interface SpellDetailProps {
  spell: SpellDTO;
  onEdit: (spell: SpellDTO) => void;
  onCopy: (spell: SpellDTO) => void;
}

const buttonClass =
  "shrink-0 border border-[#2A2A2A] bg-[#111111] px-4 py-2 text-sm tracking-wide text-gray-300 transition hover:bg-[#1A1A1A]";

function subtitle(spell: SpellDTO): string {
  const school = SPELL_SCHOOL_LABELS[spell.school];
  const base =
    spell.level === 0 ? `${school} cantrip` : `Level ${spell.level} ${school.toLowerCase()}`;
  return spell.ritual ? `${base} (ritual)` : base;
}

export default function SpellDetail({ spell, onEdit, onCopy }: SpellDetailProps) {
  const rows: Array<[string, string]> = [
    ["Casting Time", formatCastingTime(spell)],
    ["Range", formatRange(spell)],
  ];
  const area = formatAreaOfEffect(spell);
  if (area) rows.push(["Area", area]);
  rows.push(["Components", formatComponents(spell)]);
  rows.push(["Duration", formatDuration(spell)]);

  return (
    <div className="px-8 py-6">
      <div className="flex items-start justify-between gap-4">
        <div>
          <div className="flex items-center gap-2">
            <h2 className="text-xl tracking-wide text-[#EDEDED]">{spell.name}</h2>
            {isHomebrew(spell) && <HomebrewBadge />}
          </div>
          <p className="mt-0.5 text-sm text-gray-500">{subtitle(spell)}</p>
        </div>
        {isHomebrew(spell) ? (
          <button onClick={() => onEdit(spell)} className={buttonClass}>
            Edit
          </button>
        ) : (
          <button onClick={() => onCopy(spell)} className={buttonClass}>
            Copy as homebrew
          </button>
        )}
      </div>

      <dl className="mt-6 grid grid-cols-[max-content_1fr] gap-x-6 gap-y-2 text-sm">
        {rows.map(([label, value]) => (
          <Fragment key={label}>
            <dt className="text-gray-500">{label}</dt>
            <dd className="text-[#EDEDED]">{value}</dd>
          </Fragment>
        ))}
      </dl>

      {spell.description && (
        <p className="mt-6 whitespace-pre-line text-sm leading-relaxed text-gray-300">
          {spell.description}
        </p>
      )}

      {spell.higherLevelDescription && (
        <div className="mt-4">
          <h3 className="text-xs uppercase tracking-widest text-gray-500">At Higher Levels</h3>
          <p className="mt-1 whitespace-pre-line text-sm leading-relaxed text-gray-300">
            {spell.higherLevelDescription}
          </p>
        </div>
      )}
    </div>
  );
}
