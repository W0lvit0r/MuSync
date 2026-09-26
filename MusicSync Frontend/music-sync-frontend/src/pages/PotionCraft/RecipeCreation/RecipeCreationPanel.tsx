import { useEffect, useState } from "react";
import { getCatalog } from "@/services/inventoryService";
import { createRecipe } from "@/services/potionCraftService";
import { CatalogItemDTO } from "@/types/InventoryTypes";
import { CreateRecipeIngredientRequestDTO } from "@/types/PotionCraftTypes";
import CatalogItemSearchSelect from "./CatalogItemSearchSelect";

const MAX_INGREDIENTS = 6;

interface IngredientRow {
  catalogItemId: number | null;
  quantity: number;
}

function emptyRow(): IngredientRow {
  return { catalogItemId: null, quantity: 0 };
}

interface RecipeCreationPanelProps {
  campaignId: number;
  dmUserId: number;
  onCreated: () => void;
}

// The "Create Recipe" box on the DM's PotionCraft view (MUSYNC-37). The
// enable rule for the button below is reverse-engineered from
// RecipeService.createRecipe (Jira's own AC for this was cut off mid-
// sentence): name non-blank, hours/dc >= 1, a result item selected, at
// least one ingredient row with both an item and quantity >= 1, and no
// duplicate ingredient selections. A row without a selected item is
// treated as a still-empty placeholder — ignored, not submitted, and not
// counted toward "at least one ingredient."
export default function RecipeCreationPanel({
  campaignId,
  dmUserId,
  onCreated,
}: RecipeCreationPanelProps) {
  const [catalog, setCatalog] = useState<CatalogItemDTO[]>([]);
  const [formVersion, setFormVersion] = useState(0);
  const [name, setName] = useState("");
  const [rows, setRows] = useState<IngredientRow[]>([emptyRow()]);
  const [hours, setHours] = useState<number | "">("");
  const [dc, setDc] = useState<number | "">("");
  const [resultItemId, setResultItemId] = useState<number | null>(null);
  const [error, setError] = useState<string | null>(null);
  const [submitting, setSubmitting] = useState(false);

  useEffect(() => {
    getCatalog(campaignId, dmUserId)
      .then(setCatalog)
      .catch((err) => {
        console.error("Failed to load catalog:", err);
        setError("Failed to load item catalog.");
      });
  }, [campaignId, dmUserId]);

  // Ingredient rows are scoped to the INGREDIENTS item type — the result
  // item is not (a potion's reward is typically GEAR/MAGIC_ITEMS/MISC).
  const ingredientItems = catalog.filter(
    (item) => item.itemType === "INGREDIENTS",
  );

  const filledRows = rows.filter((row) => row.catalogItemId !== null);
  const filledIds = filledRows.map((row) => row.catalogItemId);
  const hasDuplicateIngredients = new Set(filledIds).size !== filledIds.length;
  const allFilledRowsValid = filledRows.every((row) => row.quantity >= 1);

  const canCreate =
    name.trim().length > 0 &&
    typeof hours === "number" &&
    hours >= 1 &&
    typeof dc === "number" &&
    dc >= 1 &&
    resultItemId !== null &&
    filledRows.length >= 1 &&
    allFilledRowsValid &&
    !hasDuplicateIngredients;

  function updateRow(index: number, patch: Partial<IngredientRow>) {
    setRows((prev) =>
      prev.map((row, i) => (i === index ? { ...row, ...patch } : row)),
    );
  }

  function addRow() {
    setRows((prev) =>
      prev.length < MAX_INGREDIENTS ? [...prev, emptyRow()] : prev,
    );
  }

  function removeRow(index: number) {
    setRows((prev) =>
      prev.length > 1 ? prev.filter((_, i) => i !== index) : prev,
    );
  }

  async function handleCreate() {
    if (
      !canCreate ||
      typeof hours !== "number" ||
      typeof dc !== "number" ||
      resultItemId === null
    ) {
      return;
    }
    setSubmitting(true);
    setError(null);
    try {
      const ingredients: CreateRecipeIngredientRequestDTO[] = filledRows.map(
        (row) => ({
          catalogItemId: row.catalogItemId as number,
          quantity: row.quantity,
        }),
      );
      await createRecipe(String(campaignId), dmUserId, {
        name: name.trim(),
        ingredients,
        hours,
        dc,
        itemResultCatalogItemId: resultItemId,
      });
      setName("");
      setRows([emptyRow()]);
      setHours("");
      setDc("");
      setResultItemId(null);
      setFormVersion((v) => v + 1);
      onCreated();
    } catch (err) {
      console.error("Failed to create recipe:", err);
      setError("Failed to create recipe.");
    } finally {
      setSubmitting(false);
    }
  }

  return (
    <div className="border border-[#1E1E1E] bg-[#111111] p-4">
      <h2 className="mb-3 text-lg tracking-wide text-[#EDEDED]">
        Create Recipe
      </h2>

      <input
        value={name}
        onChange={(e) => setName(e.target.value)}
        placeholder="Recipe name"
        className="w-full border border-black bg-[#0B0B0B] px-3 py-2 text-sm text-[#EDEDED]"
      />

      <div className="mt-3 flex flex-col gap-2">
        <p className="text-xs tracking-wide text-gray-500">Ingredients</p>
        {rows.map((row, index) => (
          <div
            key={`${formVersion}-${index}`}
            className="flex items-center gap-2"
          >
            <div className="flex-1">
              <CatalogItemSearchSelect
                items={ingredientItems}
                value={row.catalogItemId}
                onChange={(id) => updateRow(index, { catalogItemId: id })}
                placeholder="Search ingredient..."
              />
            </div>
            <input
              type="number"
              min={0}
              value={row.quantity}
              onChange={(e) =>
                updateRow(index, {
                  quantity: Math.max(0, parseInt(e.target.value) || 0),
                })
              }
              className="w-20 border border-[#2A2A2A] bg-[#0B0B0B] px-2 py-1 text-center text-sm text-[#EDEDED]"
            />
            <button
              type="button"
              onClick={() => removeRow(index)}
              disabled={rows.length <= 1}
              className="border border-black bg-[#151515] px-2 py-1 text-xs text-gray-400 transition hover:bg-[#1E1E1E] disabled:cursor-not-allowed disabled:opacity-30"
            >
              ✕
            </button>
          </div>
        ))}
        <button
          type="button"
          onClick={addRow}
          disabled={rows.length >= MAX_INGREDIENTS}
          className="self-start border border-black bg-[#151515] px-3 py-1 text-sm text-gray-400 transition hover:bg-[#1E1E1E] disabled:cursor-not-allowed disabled:opacity-30"
        >
          + Add ingredient
        </button>
      </div>

      <div className="mt-3 flex gap-3">
        <label className="flex-1 text-xs tracking-wide text-gray-500">
          Hours
          <input
            type="number"
            min={1}
            value={hours}
            onChange={(e) =>
              setHours(
                e.target.value === ""
                  ? ""
                  : Math.max(1, parseInt(e.target.value) || 1),
              )
            }
            className="mt-1 w-full border border-[#2A2A2A] bg-[#0B0B0B] px-2 py-1 text-sm text-[#EDEDED]"
          />
        </label>
        <label className="flex-1 text-xs tracking-wide text-gray-500">
          DC
          <input
            type="number"
            min={1}
            value={dc}
            onChange={(e) =>
              setDc(
                e.target.value === ""
                  ? ""
                  : Math.max(1, parseInt(e.target.value) || 1),
              )
            }
            className="mt-1 w-full border border-[#2A2A2A] bg-[#0B0B0B] px-2 py-1 text-sm text-[#EDEDED]"
          />
        </label>
      </div>

      <div className="mt-3">
        <p className="mb-1 text-xs tracking-wide text-gray-500">
          Result item
        </p>
        <CatalogItemSearchSelect
          key={`result-${formVersion}`}
          items={catalog}
          value={resultItemId}
          onChange={setResultItemId}
          placeholder="Search item..."
        />
      </div>

      {hasDuplicateIngredients && (
        <p className="mt-2 text-xs text-red-500">
          Each ingredient may only be selected once.
        </p>
      )}
      {error && <p className="mt-2 text-sm text-red-400">{error}</p>}

      <div className="mt-4 flex justify-end">
        <button
          onClick={handleCreate}
          disabled={!canCreate || submitting}
          className="border border-[#2A2A2A] bg-indigo-700 px-4 py-2 text-sm tracking-wide text-white transition hover:bg-indigo-600 disabled:cursor-not-allowed disabled:bg-[#1A1A1A] disabled:text-gray-500"
        >
          {submitting ? "Creating..." : "Create Recipe"}
        </button>
      </div>
    </div>
  );
}
