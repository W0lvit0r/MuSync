import { CharacterDTO, ModifiedValueDTO } from "@/types/CharacterSheetTypes";
import { abilityModifier, buildMulticlassLine, formatModifier } from "./abilitiesSavingThrowsUtils";
import { MISSING_VALUE, formatOptionalValue, modifiedValue, breakdownTitle } from "./modifiedValueUtils";

interface AbilityBlock {
  label: string;
  score: ModifiedValueDTO | null;
  savingThrow: ModifiedValueDTO | null;
  color: string;
}

interface AbilitiesSavingThrowsProps {
  character: CharacterDTO;
}

export default function AbilitiesSavingThrows({ character }: AbilitiesSavingThrowsProps) {
  // Layout matches the epic's mockup: left column STR/DEX/CON, right column
  // INT/WIS/CHA, each ability color-coded.
  const leftColumn: AbilityBlock[] = [
    {
      label: "STR",
      score: character.strength,
      savingThrow: character.savingThrowStrength,
      color: "bg-red-900",
    },
    {
      label: "DEX",
      score: character.dexterity,
      savingThrow: character.savingThrowDexterity,
      color: "bg-green-900",
    },
    {
      label: "CON",
      score: character.constitution,
      savingThrow: character.savingThrowConstitution,
      color: "bg-orange-900",
    },
  ];
  const rightColumn: AbilityBlock[] = [
    {
      label: "INT",
      score: character.intelligence,
      savingThrow: character.savingThrowIntelligence,
      color: "bg-blue-900",
    },
    {
      label: "WIS",
      score: character.wisdom,
      savingThrow: character.savingThrowWisdom,
      color: "bg-gray-600",
    },
    {
      label: "CHA",
      score: character.charisma,
      savingThrow: character.savingThrowCharisma,
      color: "bg-yellow-700",
    },
  ];

  function renderAbility({ label, score, savingThrow, color }: AbilityBlock) {
    // The ability score itself is calculated (Modifications applied); its
    // modifier is still the standard D&D formula over that final score.
    const scoreValue = modifiedValue(score);
    // savingThrow arrives with the proficiency bonus and any Modifications
    // already folded in -- display it as calculated, don't add to it.
    const savingThrowValue = modifiedValue(savingThrow);

    return (
      <div
        key={label}
        data-testid={`ability-${label.toLowerCase()}`}
        className="flex items-center gap-3"
      >
        <div
          className={`flex flex-col items-center rounded px-3 py-1.5 text-[#EDEDED] ${color}`}
          title={breakdownTitle(score)}
        >
          <span className="text-xs text-gray-300">{formatOptionalValue(score)}</span>
          <span className="text-lg font-semibold">
            {scoreValue === null ? MISSING_VALUE : formatModifier(abilityModifier(scoreValue))}
          </span>
        </div>
        <div
          data-testid={`saving-throw-${label.toLowerCase()}`}
          className={`flex flex-col items-center rounded px-2 py-1 text-sm text-[#EDEDED] ${color} opacity-80`}
          title={breakdownTitle(savingThrow)}
        >
          <span>
            {savingThrowValue === null ? MISSING_VALUE : formatModifier(savingThrowValue)}
          </span>
        </div>
        <span className="text-xs tracking-wide text-gray-500">{label}</span>
      </div>
    );
  }

  return (
    <div className="flex w-full max-w-2xl flex-col items-center gap-6">
      <div className="text-center">
        <h2 className="text-2xl tracking-wide">{character.name}</h2>
        <div className="mt-1 flex flex-wrap items-center justify-center gap-3 text-sm text-gray-400">
          <span>{character.species}</span>
          <span>{buildMulticlassLine(character.classes)}</span>
          {/* P6: only when not blank (an imported character may have none). */}
          {character.background?.trim() && <span>{character.background.trim()}</span>}
        </div>
      </div>

      <div className="grid grid-cols-2 gap-x-12 gap-y-4">
        <div className="flex flex-col gap-3">{leftColumn.map(renderAbility)}</div>
        <div className="flex flex-col gap-3">{rightColumn.map(renderAbility)}</div>
      </div>
    </div>
  );
}
