import {
  CONSENT_COLOR_LABELS,
  ConsentColor,
  ConsentSheetEntryDTO,
} from "@/types/ConsentSheetTypes";

const COLOR_ORDER: ConsentColor[] = ["GREEN", "YELLOW", "RED"];

const COLOR_STYLES: Record<ConsentColor, string> = {
  GREEN: "border-green-700 bg-green-900/60 text-green-300",
  YELLOW: "border-yellow-700 bg-yellow-900/60 text-yellow-300",
  RED: "border-red-700 bg-red-900/60 text-red-300",
};

interface TopicSelectorRowProps {
  entry: ConsentSheetEntryDTO;
  onSelect: (color: ConsentColor) => void;
}

export default function TopicSelectorRow({
  entry,
  onSelect,
}: TopicSelectorRowProps) {
  return (
    <div className="flex flex-col gap-3 border-b border-[#1E1E1E] px-8 py-4 sm:flex-row sm:items-center sm:justify-between">
      <div className="sm:max-w-[60%]">
        <p className="text-sm text-[#EDEDED]">{entry.topicName}</p>
        {entry.description && (
          <p className="mt-0.5 text-xs text-gray-500">{entry.description}</p>
        )}
      </div>
      <div className="flex gap-2">
        {COLOR_ORDER.map((color) => (
          <button
            key={color}
            title={CONSENT_COLOR_LABELS[color]}
            onClick={() => onSelect(color)}
            className={`border px-3 py-1.5 text-xs tracking-wide transition ${
              entry.color === color
                ? COLOR_STYLES[color]
                : "border-[#2A2A2A] bg-[#111111] text-gray-500 hover:bg-[#1A1A1A]"
            }`}
          >
            {color}
          </button>
        ))}
      </div>
    </div>
  );
}
