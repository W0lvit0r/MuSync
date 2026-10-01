import { CharacterDTO } from "@/types/CharacterSheetTypes";
import { MISSING_VALUE, formatOptionalModifier, formatOptionalValue, breakdownTitle } from "./modifiedValueUtils";
import { formatEnumLabel, orderSenses, orderSpeeds } from "./defensesMovementUtils";

interface DefensesMovementProps {
  character: CharacterDTO;
}

function StatBlock({
  label,
  value,
  title,
  testId,
}: {
  label: string;
  value: string | number;
  title?: string;
  testId?: string;
}) {
  return (
    <div data-testid={testId} className="flex flex-col items-center rounded bg-[#151515] px-4 py-2" title={title}>
      <span className="text-lg font-semibold">{value}</span>
      <span className="text-xs tracking-wide text-gray-500">{label}</span>
    </div>
  );
}

export default function DefensesMovement({ character }: DefensesMovementProps) {
  // speeds[] is sparse -- an absent movement type simply isn't in the list, so
  // there's nothing to filter out; ordering is all the display needs.
  const speeds = orderSpeeds(character.speeds);
  const senses = orderSenses(character.senses);
  const passives = [
    { key: "perception", label: "Perception", value: character.passivePerception },
    { key: "insight", label: "Insight", value: character.passiveInsight },
    { key: "investigation", label: "Investigation", value: character.passiveInvestigation },
  ];

  return (
    <div className="flex w-full max-w-2xl flex-col items-center gap-6">
      <div className="flex flex-wrap items-center justify-center gap-8">
        <StatBlock
          label="HP"
          value={`${character.currentHp} / ${formatOptionalValue(character.maxHp)}`}
          title={breakdownTitle(character.maxHp)}
        />
        <StatBlock
          testId="stat-ac"
          label="AC"
          value={formatOptionalValue(character.armorClass)}
          title={breakdownTitle(character.armorClass)}
        />
        <StatBlock
          label="Initiative"
          value={formatOptionalModifier(character.initiative)}
          title={breakdownTitle(character.initiative)}
        />
        <StatBlock
          testId="stat-proficiency-bonus"
          label="Proficiency"
          value={formatOptionalModifier(character.proficiencyBonus)}
          title={breakdownTitle(character.proficiencyBonus)}
        />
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
            {speeds.length === 0 ? (
              <span className="text-gray-600">None</span>
            ) : (
              speeds.map((entry) => (
                <span key={entry.type} data-testid={`movement-${entry.type.toLowerCase()}`}>
                  {formatEnumLabel(entry.type)} {entry.value}ft.
                </span>
              ))
            )}
          </div>
        </div>
      </div>

      <div className="grid w-full grid-cols-2 gap-8">
        <div>
          <h3 className="mb-2 text-sm tracking-wide text-gray-400">Passive Scores</h3>
          <div className="flex flex-col gap-1 text-sm">
            {passives.map((p) => (
              <span key={p.key} data-testid={`passive-${p.key}`} title={breakdownTitle(p.value)}>
                {p.label} <span>{formatOptionalValue(p.value)}</span>
              </span>
            ))}
          </div>
        </div>

        <div>
          <h3 className="mb-2 text-sm tracking-wide text-gray-400">Senses</h3>
          <div data-testid="senses-list" className="flex flex-col gap-1 text-sm">
            {senses.length === 0 ? (
              <span className="text-gray-600">None</span>
            ) : (
              senses.map((entry) => (
                <span
                  key={entry.type}
                  data-testid={`sense-${entry.type.toLowerCase()}`}
                  title={breakdownTitle(entry)}
                >
                  {formatEnumLabel(entry.type)} {entry.value}ft.
                </span>
              ))
            )}
          </div>
        </div>
      </div>

      <div data-testid="carrying-capacity" className="text-sm text-gray-400">
        Carry {character.carryingCapacity ?? MISSING_VALUE} lb. · Push/Drag/Lift {character.pushDragLift ?? MISSING_VALUE} lb.
      </div>
    </div>
  );
}
