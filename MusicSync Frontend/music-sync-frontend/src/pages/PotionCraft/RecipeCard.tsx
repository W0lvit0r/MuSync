import { RecipeDTO } from "@/types/PotionCraftTypes";

interface RecipeCardProps {
  recipe: RecipeDTO;
  onLearnClick: (recipe: RecipeDTO) => void;
}

export default function RecipeCard({ recipe, onLearnClick }: RecipeCardProps) {
  const percent =
    recipe.dc > 0
      ? Math.min(100, Math.round((recipe.learnedAmount / recipe.dc) * 100))
      : 0;

  return (
    <div className="flex flex-col border border-[#1E1E1E] bg-[#111111] p-4">
      <div className="flex items-start justify-between">
        <h3 className="text-lg tracking-wide">{recipe.name}</h3>
        {recipe.learned && (
          <span className="border border-emerald-700 bg-emerald-950 px-2 py-0.5 text-xs tracking-wide text-emerald-400">
            Learned
          </span>
        )}
      </div>

      <p className="mt-1 text-sm text-gray-500">
        Result: {recipe.itemResult.name}
      </p>

      <div className="mt-2 text-xs text-gray-500">
        <span>DC {recipe.dc}</span>
        <span className="mx-2">·</span>
        <span>{recipe.hours}h to brew</span>
      </div>

      <ul className="mt-2 space-y-0.5 text-xs text-gray-500">
        {recipe.ingredients.map((ingredient) => (
          <li key={ingredient.catalogItem.id}>
            {ingredient.quantity}x {ingredient.catalogItem.name}
          </li>
        ))}
      </ul>

      <div className="mt-3 h-2 w-full border border-black bg-[#0B0B0B]">
        <div
          className="h-full bg-indigo-600 transition-all duration-200"
          style={{ width: `${percent}%` }}
        />
      </div>
      <div className="mt-1 text-xs text-gray-500">
        {recipe.learnedAmount} / {recipe.dc}
      </div>

      <button
        onClick={recipe.learned ? undefined : () => onLearnClick(recipe)}
        disabled={recipe.learned}
        title={recipe.learned ? "Coming in a future update" : undefined}
        className="mt-3 border border-[#2A2A2A] bg-[#1A1A1A] px-4 py-2 text-sm tracking-wide text-gray-500 enabled:bg-indigo-700 enabled:text-white enabled:transition enabled:hover:bg-indigo-600 disabled:cursor-not-allowed"
      >
        {recipe.learned ? "Brew" : "Learn"}
      </button>
    </div>
  );
}
