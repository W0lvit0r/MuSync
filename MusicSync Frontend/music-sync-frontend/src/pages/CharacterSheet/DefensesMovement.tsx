import { CharacterDTO } from "@/types/CharacterSheetTypes";
import { formatModifier } from "./abilitiesSavingThrowsUtils";
import { formatEnumLabel, buildMovementEntries } from "./defensesMovementUtils";

interface DefensesMovementProps {
  character: CharacterDTO;
}

export default function DefensesMovement({ character }: DefensesMovementProps) {
  const movementEntries = buildMovementEntries(character);

  return (
    <div className="flex w-full max-w-2xl flex-col items-center gap-6">
      <div className="flex items-center gap-8">
        <div className="flex flex-col items-center rounded bg-[#151515] px-4 py-2">
          <span className="text-lg font-semibold">
            {character.currentHp} / {character.maxHp}
          </span>
          <span className="text-xs tracking-wide text-gray-500">HP</span>
        </div>
        <div className="flex flex-col items-center rounded bg-[#151515] px-4 py-2">
          <span className="text-lg font-semibold">{character.armorClass}</span>
          <span className="text-xs tracking-wide text-gray-500">AC</span>
        </div>
        <div className="flex flex-col items-center rounded bg-[#151515] px-4 py-2">
          <span className="text-lg font-semibold">{formatModifier(character.initiative)}</span>
          <span className="text-xs tracking-wide text-gray-500">Initiative</span>
        </div>
      </div>

      <div className="grid w-full grid-cols-2 gap-8">
        <div>
          <h3 className="mb-2 text-sm tracking-wide text-gray-400">Defenses</h3>
          <div data-testid="defenses-list" className="flex flex-col gap-1 text-sm">
            {character.defenses.length === 0 ? (
              <span className="text-gray-600">None</span>
            ) : (
              character.defenses.map((defense, index) => (
                <span key={index}>
                  {formatEnumLabel(defense.defenseType)} — {formatEnumLabel(defense.defendable)}
                </span>
              ))
            )}
          </div>
        </div>

        <div>
          <h3 className="mb-2 text-sm tracking-wide text-gray-400">Movement</h3>
          <div data-testid="movement-list" className="flex flex-col gap-1 text-sm">
            {movementEntries.length === 0 ? (
              <span className="text-gray-600">None</span>
            ) : (
              movementEntries.map((entry) => (
                <span key={entry.label}>
                  {entry.label} {entry.speed}ft.
                </span>
              ))
            )}
          </div>
        </div>
      </div>
    </div>
  );
}
