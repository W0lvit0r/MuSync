import { useEffect, useState } from "react";
import { X } from "lucide-react";
import ModalShell from "@/pages/PotionCraft/ModalShell";
import { getProficiencyLabels } from "@/services/characterSheetService";
import { CharacterDTO, ProficiencyLabelsDTO } from "@/types/CharacterSheetTypes";
import { sortedProficiencyLabels } from "./specialProficienciesUtils";

interface SpecialProficienciesModalProps {
  character: CharacterDTO;
  onClose: () => void;
}

// MUSYNC-251. Read-only view of the four typed proficiency sets MUSYNC-119
// persists. The character payload already carries them, so nothing about
// the character is fetched here -- only the display names (MUSYNC-250),
// which are global reference data and are loaded lazily when the window is
// first opened.
export default function SpecialProficienciesModal({
  character,
  onClose,
}: SpecialProficienciesModalProps) {
  const [labels, setLabels] = useState<ProficiencyLabelsDTO | null>(null);

  useEffect(() => {
    let cancelled = false;

    async function loadLabels() {
      try {
        const loaded = await getProficiencyLabels();
        if (!cancelled) setLabels(loaded);
      } catch (err) {
        // Non-fatal: every entry falls back to a prettified constant, so the
        // window still answers "what am I proficient in?" -- only the
        // punctuation of a few names is lost. An error banner over a list
        // that is in fact correct would be worse.
        if (!cancelled) console.error("Failed to load proficiency labels:", err);
      }
    }

    loadLabels();
    return () => {
      cancelled = true;
    };
  }, []);

  const sections = [
    {
      key: "weapon",
      heading: "Weapon Proficiencies",
      entries: sortedProficiencyLabels(
        character.weaponProficiencies,
        labels?.weaponProficiencies,
      ),
    },
    {
      key: "tool",
      heading: "Tool Proficiencies",
      entries: sortedProficiencyLabels(character.toolProficiencies, labels?.toolProficiencies),
    },
    {
      key: "armor",
      heading: "Armor Proficiencies",
      entries: sortedProficiencyLabels(character.armorProficiencies, labels?.armorProficiencies),
    },
    {
      key: "language",
      heading: "Languages",
      entries: sortedProficiencyLabels(character.languages, labels?.languages),
    },
  ];

  return (
    <ModalShell wide>
      <div className="flex items-center justify-between">
        <h2 className="text-lg tracking-wide text-[#EDEDED]">Special Proficiencies</h2>
        <button
          aria-label="Close"
          onClick={onClose}
          className="text-gray-500 transition hover:text-[#EDEDED]"
        >
          <X className="size-4" />
        </button>
      </div>

      <div className="mt-4 flex flex-col gap-4">
        {sections.map(({ key, heading, entries }) => (
          <section key={key} data-testid={`proficiency-section-${key}`}>
            <h3 className="mb-1 text-xs uppercase tracking-wide text-gray-500">{heading}</h3>
            {entries.length === 0 ? (
              // Rendered rather than hidden so "I have none" stays
              // distinguishable from "this failed to load".
              <p className="text-sm text-gray-600">None</p>
            ) : (
              <ul className="flex flex-wrap gap-x-4 gap-y-1 text-sm text-[#EDEDED]">
                {entries.map((entry) => (
                  <li key={entry}>{entry}</li>
                ))}
              </ul>
            )}
          </section>
        ))}
      </div>
    </ModalShell>
  );
}
