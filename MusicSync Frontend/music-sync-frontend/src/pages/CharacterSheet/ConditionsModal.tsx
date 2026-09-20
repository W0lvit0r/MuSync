import { ReactNode, useEffect, useState } from "react";
import { X } from "lucide-react";
import ModalShell from "@/pages/PotionCraft/ModalShell";
import { useCharacterConditions } from "@/hooks/useCharacterConditions";
import { getConditionDefinitions } from "@/services/characterSheetService";
import {
  CharacterConditionDTO,
  CharacterDTO,
  ConditionDefinitionDTO,
  Conditions,
} from "@/types/CharacterSheetTypes";
import {
  bucketConditions,
  canApply,
  canUnapply,
  conditionLabel,
  definitionsByCondition,
  disabledReason,
} from "./conditionsUtils";

interface ConditionsModalProps {
  campaignId: number;
  userId: number;
  character: CharacterDTO;
  onClose: () => void;
}

// Both of these live at module level, NOT inside ConditionsModal. A
// component defined in a render body is a new component type on every
// render, so React unmounts and remounts the whole subtree each time --
// which would tear down every row on each keystroke of state.

function ConditionRow({
  row,
  label,
  description,
  expanded,
  pending,
  onToggleDescription,
  onToggleApplied,
}: {
  row: CharacterConditionDTO;
  label: string;
  description: string | undefined;
  expanded: boolean;
  pending: boolean;
  onToggleDescription: () => void;
  onToggleApplied: () => void;
}) {
  const enabled = row.applied ? canUnapply(row) : canApply(row);
  const reason = disabledReason(row);
  // Only rendered when the control is actually disabled: disabledReason and
  // canApply/canUnapply disagree for one row shape (applied, MANUAL source,
  // immune) -- immunity blocks applying, never removing, so the control
  // stays live even though disabledReason still names the immunity. Gating
  // the caption on !enabled keeps a live Unapply button from being captioned
  // "Immune".
  const showReason = !enabled && !!reason;
  const reasonId = showReason ? `condition-reason-${row.condition}` : undefined;

  return (
    <div
      data-testid={`condition-row-${row.condition}`}
      className="flex flex-col gap-1 rounded bg-[#151515] px-3 py-2"
    >
      <div className="flex items-center justify-between">
        <button
          onClick={onToggleDescription}
          disabled={pending}
          aria-expanded={expanded}
          className="text-sm text-[#EDEDED] transition hover:text-white disabled:cursor-not-allowed disabled:opacity-50"
        >
          {label}
        </button>
        <button
          onClick={onToggleApplied}
          disabled={!enabled || pending}
          aria-describedby={reasonId}
          className="border border-[#2A2A2A] px-2 py-1 text-xs tracking-wide text-gray-400 transition hover:bg-[#1A1A1A] disabled:cursor-not-allowed disabled:opacity-50"
        >
          {row.applied ? "Unapply" : "Apply"}
        </button>
      </div>
      {showReason && (
        <p id={reasonId} className="text-xs text-gray-500">
          {reason}
        </p>
      )}
      {expanded && (
        <p className="text-xs text-gray-400">{description ?? "No description available."}</p>
      )}
    </div>
  );
}

function Section({
  id,
  heading,
  empty,
  children,
}: {
  id: string;
  heading: string;
  empty: boolean;
  children: ReactNode;
}) {
  return (
    <section data-testid={`conditions-section-${id}`}>
      <h3 className="mb-1 text-xs uppercase tracking-wide text-gray-500">{heading}</h3>
      {/* Rendered rather than hidden so "I have none" stays distinguishable
          from "this failed to load" -- same choice SpecialProficienciesModal
          made. */}
      {empty ? <p className="text-sm text-gray-600">None</p> : <div className="flex flex-col gap-1">{children}</div>}
    </section>
  );
}

// MUSYNC-257. Second window of the kind MUSYNC-251 established: a button at
// the foot of SkillPanels opening a ModalShell. Unlike that one it both
// reads a projection and writes, so it needs campaignId/userId as well as
// the character.
export default function ConditionsModal({
  campaignId,
  userId,
  character,
  onClose,
}: ConditionsModalProps) {
  const { rows, loading, error, pendingCondition, apply, unapply } =
    useCharacterConditions(campaignId, character.id, userId);
  const [definitions, setDefinitions] = useState<
    Map<Conditions, ConditionDefinitionDTO> | undefined
  >(undefined);
  const [openDescription, setOpenDescription] = useState<Conditions | null>(null);

  useEffect(() => {
    let cancelled = false;

    async function loadDefinitions() {
      try {
        const loaded = await getConditionDefinitions();
        if (!cancelled) setDefinitions(definitionsByCondition(loaded));
      } catch (err) {
        // Non-fatal, same reasoning as SpecialProficienciesModal: every row
        // falls back to a prettified constant, so the window still answers
        // "what do I have?" -- only the descriptions are lost. An error
        // banner over a list that is in fact correct would be worse.
        if (!cancelled) console.error("Failed to load condition descriptions:", err);
      }
    }

    loadDefinitions();
    return () => {
      cancelled = true;
    };
  }, []);

  const { applied, unapplied } = bucketConditions(rows, definitions);
  // The rows request failed and there is nothing to show -- suppress both
  // sections rather than rendering "None" next to the error banner.
  // Otherwise "I have none" and "this failed to load" read identically,
  // which is exactly what Section's own rationale (below) says to avoid.
  const rowsFailed = Boolean(error) && rows.length === 0;

  // A plain helper producing elements, not a component type -- safe to define
  // here, unlike the two components above.
  const renderRow = (row: CharacterConditionDTO) => (
    <ConditionRow
      key={row.condition}
      row={row}
      label={conditionLabel(row.condition, definitions)}
      description={definitions?.get(row.condition)?.description}
      expanded={openDescription === row.condition}
      pending={pendingCondition === row.condition}
      onToggleDescription={() =>
        setOpenDescription((open) => (open === row.condition ? null : row.condition))
      }
      onToggleApplied={() => (row.applied ? unapply(row.condition) : apply(row.condition))}
    />
  );

  return (
    <ModalShell wide>
      <div className="flex items-center justify-between">
        <h2 className="text-lg tracking-wide text-[#EDEDED]">Conditions</h2>
        <button
          aria-label="Close"
          onClick={onClose}
          className="text-gray-500 transition hover:text-[#EDEDED]"
        >
          <X className="size-4" />
        </button>
      </div>

      <div className="mt-4 flex flex-col gap-4">
        {/* Always present, always read-only. No control at all rather than a
            disabled one: a disabled control invites a click and implies the
            feature is coming. MUSYNC-258 adds the real ones. */}
        <section
          data-testid="conditions-section-header"
          className="flex flex-col gap-1 text-sm text-[#EDEDED]"
        >
          <div className="flex justify-between">
            <span>Strain</span>
            <span>{`${character.strain}/${character.tenacity}`}</span>
          </div>
          <div className="flex justify-between">
            <span>Tenacity</span>
            <span>{`${character.tenacity}/${character.tenacity}`}</span>
          </div>
        </section>

        {error && <p className="text-sm text-red-500">{error}</p>}

        {loading ? (
          <p className="text-sm text-gray-600">Loading...</p>
        ) : rowsFailed ? null : (
          <>
            <Section id="applied" heading="Conditions" empty={applied.length === 0}>
              {applied.map(renderRow)}
            </Section>
            <Section id="unapplied" heading="Not Applied" empty={unapplied.length === 0}>
              {unapplied.map(renderRow)}
            </Section>
          </>
        )}
      </div>
    </ModalShell>
  );
}
