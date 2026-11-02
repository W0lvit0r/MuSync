import { BackgroundEquipmentDTO, BackgroundEquipmentRequestDTO } from "@/types/BackgroundsTypes";

// The editor's draft of one equipment row. Rows are identified by their
// position only: the server's row ids change on every save and can be null.
// An item's name is optional so an id the catalogue no longer lists survives.
export interface EquipmentDraftItem {
  id: number;
  name?: string | null;
}

export interface EquipmentDraftRow {
  // A client-only React key, never sent. It stays with the row through a move
  // or a removal (the server's row id can't serve: it changes on every save).
  // Optional so a row without one falls back to its position.
  key?: string;
  quantity: number;
  // Only meaningful (and only sent) when the row offers several items.
  label: string;
  items: EquipmentDraftItem[];
}

let nextRowKey = 0;
export function newRowKey(): string {
  nextRowKey += 1;
  return `row-${nextRowKey}`;
}

export function toEquipmentDrafts(equipment: BackgroundEquipmentDTO[]): EquipmentDraftRow[] {
  return equipment.map((row) => ({
    key: newRowKey(),
    quantity: row.quantity,
    label: row.label ?? "",
    items: row.items.map((item) => ({ id: item.id, name: item.name })),
  }));
}

export function toEquipmentRequest(rows: EquipmentDraftRow[]): BackgroundEquipmentRequestDTO[] {
  return rows.map((row) => {
    const label = row.items.length > 1 ? row.label.trim() : "";
    return {
      quantity: row.quantity,
      label: label === "" ? null : label,
      itemIds: row.items.map((item) => item.id),
    };
  });
}

export function validateEquipment(rows: EquipmentDraftRow[]): string | null {
  for (let i = 0; i < rows.length; i++) {
    if (rows[i].items.length === 0) return `Equipment row ${i + 1} needs at least one item.`;
    if (!Number.isInteger(rows[i].quantity) || rows[i].quantity < 1) {
      return `Equipment row ${i + 1} needs a quantity of at least 1.`;
    }
    if (rows[i].label.trim().length > 255 && rows[i].items.length > 1) {
      return `Equipment row ${i + 1}: the label must be at most 255 characters.`;
    }
  }
  return null;
}

// Key of the saved equipment without row ids, so a response that only changed
// the ids does not clobber a draft.
export function equipmentKey(equipment: BackgroundEquipmentDTO[]): string {
  return JSON.stringify(equipment.map((row) => [row.quantity, row.label, row.items.map((i) => [i.id, i.name])]));
}
