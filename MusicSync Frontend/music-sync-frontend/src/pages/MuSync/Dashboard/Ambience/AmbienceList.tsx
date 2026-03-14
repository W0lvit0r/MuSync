import { AmbienceTrackDTO } from "@/pages/MuSync/Dashboard/MusicTypes";
import crossIcon from "@/assets/cross.png";
import playIcon from "@/assets/play-button.png";
import { useState } from "react";

interface AmbienceListProps {
  isOpen: boolean;
  sounds: AmbienceTrackDTO[];
  onSelect: (sound: AmbienceTrackDTO) => void;
  onClose: () => void;
}

export default function AmbienceList({
  isOpen,
  sounds,
  onSelect,
  onClose,
}: AmbienceListProps) {
  const [ambienceSearch, setAmbienceSearch] = useState("");

  if (!isOpen) return null;

  const filteredAmbiences = sounds.filter((sound) =>
    sound.title.toLowerCase().includes(ambienceSearch.toLowerCase()),
  );

  return (
    <div className="fixed inset-0 z-50 flex items-center justify-center bg-black/70">
      <div className="flex h-[60vh] w-[900px] flex-col border border-black bg-[#151515] shadow-[inset_0_1px_0_rgba(255,255,255,0.05)]">
        {/* Header */}
        <div className="flex items-center justify-between border-b border-black bg-[#1E1E1E] px-6 py-3 text-[#EDEDED] shadow-[inset_0_-2px_0_rgba(0,0,0,0.7)]">
          <h2 className="text-xl tracking-wide">Select Ambience</h2>
          <button
            onClick={onClose}
            className="flex h-full items-center justify-center border border-black bg-[#111111] text-white shadow-[inset_0_-2px_0_rgba(0,0,0,0.6)] hover:bg-[#1E1E1E]"
          >
            <img
              src={crossIcon}
              alt="BACK"
              className="pointer-events-none h-7 w-7 brightness-125 contrast-125 drop-shadow-[0_0_1px_rgba(255,255,255,0.8)] invert"
            />
          </button>
        </div>

        <div className="flex items-center justify-between border-b border-black bg-[#1E1E1E] px-6 py-3 text-[#EDEDED] shadow-[inset_0_-2px_0_rgba(0,0,0,0.7)]">
          <input
            type="text"
            value={ambienceSearch}
            onChange={(e) => setAmbienceSearch(e.target.value)}
            placeholder="Search playlists..."
            className="grow border border-black bg-[#111111] text-[#EDEDED] shadow-[inset_0_1px_0_rgba(255,255,255,0.05)] outline-none placeholder:text-gray-500 focus:bg-[#1A1A1A]"
          />
        </div>

        {/* List */}
        <div className="flex-1 space-y-2 overflow-y-auto p-4">
          {filteredAmbiences.map((sound) => (
            <div
              key={sound.id}
              className="flex cursor-pointer items-center justify-between border border-black bg-[#111111] px-4 py-2 text-[#EDEDED] shadow-[inset_0_1px_0_rgba(255,255,255,0.05)] transition-colors hover:bg-[#1E1E1E]"
            >
              <div className="truncate">
                <span className="tracking-wide">{sound.title}</span>
                <span className="ml-2 text-sm text-gray-400">
                  (by {sound.artist})
                </span>
              </div>

              <button
                onClick={() => onSelect(sound)}
                className="ml-4 border border-black bg-[#0B0B0B] px-4 py-1 text-[#EDEDED] shadow-[inset_0_-2px_0_rgba(0,0,0,0.6)] hover:bg-[#1E1E1E]"
              >
                <img
                  src={playIcon}
                  alt="SELECT"
                  className="pointer-events-none h-7 w-7 brightness-125 contrast-125 drop-shadow-[0_0_1px_rgba(255,255,255,0.8)] invert"
                />
              </button>
            </div>
          ))}
        </div>
      </div>
    </div>
  );
}
