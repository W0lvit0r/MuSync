export type ConsentColor = "GREEN" | "YELLOW" | "RED";

export const CONSENT_COLOR_LABELS: Record<ConsentColor, string> = {
  GREEN: "I don't have a problem with that",
  YELLOW:
    "This is okay if veiled or offstage, but if it should be onstage we should talk about it beforehand. Or maybe I am just uncertain and can adjust that in the future.",
  RED: "This is a hard line. Please do not include this topic.",
};

// RED > YELLOW > GREEN, matches the BE's "worst" ordering.
export const CONSENT_COLOR_SEVERITY: Record<ConsentColor, number> = {
  RED: 2,
  YELLOW: 1,
  GREEN: 0,
};

export interface ConsentSheetEntryDTO {
  // Carries a ConsentItem id since MUSYNC-243 — the campaign's own topic,
  // not a global one. The field kept its name so already-installed clients
  // keep working; do not rename it.
  topicId: number;
  topicName: string;
  // Null for topics the DM added without one.
  description: string | null;
  // null = nothing selected yet for this topic.
  color: ConsentColor | null;
}

// The DM's editable blueprint for one campaign. Unlike ConsentSheetEntryDTO
// this carries no color - it is the question, not anyone's answer.
export interface ConsentItemDTO {
  id: number;
  name: string;
  description: string | null;
  ordering: number;
}

// Create and rename share one body. Description is optional: a DM adding a
// topic in a hurry supplies a name alone.
export interface ConsentItemRequestDTO {
  name: string;
  description?: string | null;
}

export interface ConsentSelectionDTO {
  topicId: number;
  color: ConsentColor;
}

export interface UpsertConsentSheetRequestDTO {
  selections: ConsentSelectionDTO[];
}

export interface ConsentColorCountsDTO {
  green: number;
  yellow: number;
  red: number;
}

export interface ConsentTopicSummaryDTO {
  topicId: number;
  topicName: string;
  worst: ConsentColor;
  counts: ConsentColorCountsDTO;
}
