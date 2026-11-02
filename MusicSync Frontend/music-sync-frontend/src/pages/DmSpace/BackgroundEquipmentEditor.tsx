import { useState } from "react";
import { BackgroundItemDTO } from "@/types/BackgroundsTypes";
import { EquipmentDraftItem, EquipmentDraftRow, newRowKey } from "./backgroundEquipment";

export interface BackgroundEquipmentEditorProps {
  rows: EquipmentDraftRow[];
  // The catalogue items a row can offer.
  items: BackgroundItemDTO[];
  // Set when the item list failed to load: rows still show and are kept.
  itemsError: string | null;
  onChange?: (rows: EquipmentDraftRow[]) => void;
  readOnly?: boolean;
}

const BUTTON =
  "border border-[#2A2A2A] bg-[#151515] px-3 py-1 text-xs tracking-wide text-[#EDEDED] transition hover:bg-[#1E1E1E] disabled:cursor-not-allowed disabled:opacity-40";
const INPUT =
  "border border-[#2A2A2A] bg-[#111111] px-2 py-1 text-sm text-[#EDEDED] focus:outline-none";

function itemName(item: EquipmentDraftItem, items: BackgroundItemDTO[]): string {
  return items.find((i) => i.id === item.id)?.name ?? item.name ?? `Item #${item.id}`;
}

interface RowProps {
  number: number;
  row: EquipmentDraftRow;
  count: number;
  items: BackgroundItemDTO[];
  onRowChange: (row: EquipmentDraftRow) => void;
  onMove: (delta: number) => void;
  onRemove: () => void;
}

function EquipmentRow({ number, row, count, items, onRowChange, onMove, onRemove }: RowProps) {
  const [search, setSearch] = useState("");
  const needle = search.trim().toLowerCase();
  const offered = items.filter(
    (i) => !row.items.some((r) => r.id === i.id) && (needle === "" || i.name.toLowerCase().includes(needle)),
  );

  function addItem(id: number) {
    const found = items.find((i) => i.id === id);
    if (!found) return;
    onRowChange({ ...row, items: [...row.items, { id: found.id, name: found.name }] });
  }

  return (
    <div className="flex flex-col gap-2 border border-[#1E1E1E] px-3 py-2">
      <div className="flex flex-wrap items-center gap-2">
        <label className="text-xs text-gray-500">
          Qty
          <input
            type="number"
            min={1}
            aria-label={`Row ${number} quantity`}
            value={row.quantity}
            onChange={(e) => onRowChange({ ...row, quantity: Number(e.target.value) })}
            className={`${INPUT} ml-1 w-16`}
          />
        </label>
        <div className="flex flex-1 flex-wrap items-center gap-2">
          {row.items.map((item) => (
            <span key={item.id} className="flex items-center gap-1 border border-[#2A2A2A] px-2 py-0.5 text-sm">
              <span>{itemName(item, items)}</span>
              <button
                aria-label={`Remove ${itemName(item, items)} from row ${number}`}
                onClick={() => onRowChange({ ...row, items: row.items.filter((r) => r.id !== item.id) })}
                className="text-gray-500 hover:text-red-400"
              >
                ✕
              </button>
            </span>
          ))}
        </div>
        <button aria-label={`Move row ${number} up`} disabled={number === 1} onClick={() => onMove(-1)} className={BUTTON}>
          ↑
        </button>
        <button
          aria-label={`Move row ${number} down`}
          disabled={number === count}
          onClick={() => onMove(1)}
          className={BUTTON}
        >
          ↓
        </button>
        <button aria-label={`Remove row ${number}`} onClick={onRemove} className={BUTTON}>
          Remove
        </button>
      </div>
      {row.items.length > 1 && (
        <label className="text-xs text-gray-500">
          Label (what the player is choosing)
          <input
            type="text"
            aria-label={`Row ${number} label`}
            value={row.label}
            onChange={(e) => onRowChange({ ...row, label: e.target.value })}
            className={`${INPUT} mt-1 w-full`}
          />
        </label>
      )}
      <div className="flex flex-wrap gap-2">
        <input
          type="text"
          placeholder="Search items"
          aria-label={`Row ${number} search`}
          value={search}
          onChange={(e) => setSearch(e.target.value)}
          className={`${INPUT} w-40`}
        />
        <select
          aria-label={`Row ${number} add item`}
          value=""
          onChange={(e) => {
            if (e.target.value !== "") addItem(Number(e.target.value));
          }}
          className={`${INPUT} min-w-40`}
        >
          <option value="">Add an item...</option>
          {offered.map((i) => (
            <option key={i.id} value={i.id}>
              {i.name}
            </option>
          ))}
        </select>
      </div>
    </div>
  );
}

// A row with one item is fixed equipment; several make a choice of one. Rows
// are addressed by position and keyed by a client-only key: the server's row
// ids change on every save and are never used here.
export default function BackgroundEquipmentEditor({
  rows,
  items,
  itemsError,
  onChange,
  readOnly = false,
}: BackgroundEquipmentEditorProps) {
  function update(next: EquipmentDraftRow[]) {
    onChange?.(next);
  }

  if (readOnly) {
    return (
      <div className="flex flex-col gap-1">
        {rows.length === 0 && <p className="text-xs text-gray-500">No starting equipment.</p>}
        {rows.map((row, index) => (
          <p key={index} className="text-sm text-[#EDEDED]">
            <span className="text-gray-500">{row.quantity} x </span>
            {row.items.length > 1 && row.label.trim() !== "" && (
              <span className="text-gray-500">{row.label}: </span>
            )}
            {row.items.map((item, i) => (
              <span key={item.id}>
                {i > 0 && <span className="text-gray-500"> or </span>}
                <span>{itemName(item, items)}</span>
              </span>
            ))}
          </p>
        ))}
      </div>
    );
  }

  return (
    <div className="flex flex-col gap-2">
      {itemsError && <p className="text-xs text-red-500">{itemsError}</p>}
      {rows.length === 0 && <p className="text-xs text-gray-500">No starting equipment.</p>}
      {rows.map((row, index) => (
        <EquipmentRow
          key={row.key ?? index}
          number={index + 1}
          row={row}
          count={rows.length}
          items={items}
          onRowChange={(changed) => update(rows.map((r, i) => (i === index ? changed : r)))}
          onMove={(delta) => {
            const target = index + delta;
            if (target < 0 || target >= rows.length) return;
            const next = [...rows];
            [next[index], next[target]] = [next[target], next[index]];
            update(next);
          }}
          onRemove={() => update(rows.filter((_, i) => i !== index))}
        />
      ))}
      <div>
        <button
          onClick={() => update([...rows, { key: newRowKey(), quantity: 1, label: "", items: [] }])}
          className={BUTTON}
        >
          + Add row
        </button>
      </div>
    </div>
  );
}
