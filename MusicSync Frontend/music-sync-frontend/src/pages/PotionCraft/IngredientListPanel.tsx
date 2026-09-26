import { PlayerIngredientDTO } from "@/types/PotionCraftTypes";

interface IngredientListPanelProps {
  ingredients: PlayerIngredientDTO[];
}

export default function IngredientListPanel({
  ingredients,
}: IngredientListPanelProps) {
  return (
    <div className="w-64 shrink-0 border-r border-[#1E1E1E] bg-[#0B0B0B] p-4">
      <h2 className="mb-3 text-sm tracking-wide text-gray-500">Ingredients</h2>
      {ingredients.length === 0 ? (
        <p className="text-sm text-gray-600">No ingredients held.</p>
      ) : (
        <ul className="space-y-1">
          {ingredients.map((ingredient) => (
            <li
              key={ingredient.catalogItem.id}
              className="flex items-center justify-between text-sm text-gray-400"
            >
              <span>{ingredient.catalogItem.name}</span>
              <span className="text-gray-600">{ingredient.quantity}</span>
            </li>
          ))}
        </ul>
      )}
    </div>
  );
}
