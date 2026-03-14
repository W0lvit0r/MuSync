import {
  AmbienceTrackDTO,
  AmbienceGroupDTO,
  AmbienceSlotDTO,
} from "@/pages/MuSync/Dashboard/MusicTypes";
import { useState } from "react";
import AmbienceList from "./AmbienceList";
import { useAmbienceGroups } from "./useAmbienceGroups"; // <-- your new hook
import AmbienceSlotButton from "./AmbienceSlotButton";
import { AmbienceTab } from "./AmbienceTab";
import { AmbienceNowPlayingBar } from "./AmbienceNowPlayingBar";
import { useAmbienceMultiAudio } from "../Websocket/useAmbienceMultiAudio";
import saveIcon from "@/assets/floppy-disk.png";

interface AmbiencePanelProps {
  campaignId: number;
  sounds: AmbienceTrackDTO[];
  onPlay: (sound: AmbienceTrackDTO) => void;
  onStop: (sound: string) => void;
  playingAmbiences: (string | null)[];
  ambiencePlayer: ReturnType<typeof useAmbienceMultiAudio>;
}

export function AmbiencePanel({
  campaignId,
  sounds,
  onPlay,
  onStop,
  playingAmbiences,
  ambiencePlayer,
}: AmbiencePanelProps) {
  const {
    groups,
    activeGroup,
    activeGroupId,
    createGroup,
    saveGroup,
    updateSlot,
    setActiveGroupId,
  } = useAmbienceGroups(campaignId);

  const [isAmbienceListOpen, setIsAmbienceListOpen] = useState(false);
  const [activeSlotIndex, setActiveSlotIndex] = useState<number | null>(null);

  const handleRightClick = (e: React.MouseEvent, index: number) => {
    e.preventDefault();
    setActiveSlotIndex(index);
    setIsAmbienceListOpen(true);
  };

  const playSlot = (slot: AmbienceSlotDTO) => {
    if (slot.sound) onPlay(slot.sound);
  };

  function loadSlots(activeGroup: AmbienceGroupDTO) {
    return Array.from({ length: 12 }, (_, i) => {
      return (
        activeGroup.slots.find((s) => s.relativeId === i) ?? {
          relativeId: i,
          label: null,
          sound: null,
          color: null,
        }
      );
    });
  }

  function renderEmptyState() {
    return (
      <div className="flex h-full w-full items-center justify-center tracking-wide text-gray-500">
        NO BOARD SELECTED
      </div>
    );
  }

  function renderSlotArea() {
    return (
      <div className="flex flex-1 flex-col overflow-hidden bg-[#151515]">
        {/* Grid / Empty State */}
        <div className="flex-1 overflow-hidden pt-5">
          {activeGroup ? renderGrid(activeGroup) : renderEmptyState()}
        </div>

        {/* Save Button Footer */}
        {activeGroup && (
          <div className="flex h-[80px] border-t border-black">
            <AmbienceNowPlayingBar
              playing={playingAmbiences}
              ambiencePlayer={ambiencePlayer}
              onStop={onStop}
            />
            <button
              onClick={() => saveGroup()}
              className="h-full w-20 border-4 border-black bg-[#0B0B0B] px-6 py-2 text-[#EDEDED] transition-colors hover:bg-[#1E1E1E]"
            >
              <img
                src={saveIcon}
                alt="SAVE"
                className="pointer-events-none brightness-125 contrast-125 drop-shadow-[0_0_1px_rgba(255,255,255,0.8)] invert"
              />
            </button>
          </div>
        )}
      </div>
    );
  }

  function renderGrid(activeGroup: AmbienceGroupDTO) {
    const gridSlots = loadSlots(activeGroup);

    return (
      <div className="grid grid-cols-3 justify-items-center gap-8">
        {gridSlots.map((slot, index) => (
          <AmbienceSlotButton
            key={index}
            index={index}
            slot={slot}
            onClick={playSlot}
            onContextMenu={handleRightClick}
          />
        ))}
      </div>
    );
  }

  function renderTab(g: AmbienceGroupDTO) {
    return (
      <div className="flex-1 border-b border-black bg-[#0B0B0B]">
        <AmbienceTab
          isActive={g.id === activeGroupId}
          groupDTO={g}
          onActivate={setActiveGroupId}
          onRename={(newName) => saveGroup(newName)}
        />
      </div>
    );
  }

  function renderTabBar() {
    return (
      <div className="flex border-black bg-[#0B0B0B]">
        {groups.map(renderTab)}
        <button
          onClick={createGroup}
          className="flex-none border-l border-black bg-[#111111] px-4 py-2 text-[#EDEDED] shadow-[inset_0_-2px_0_rgba(0,0,0,0.6)] transition-colors hover:bg-[#1E1E1E]"
        >
          +
        </button>
      </div>
    );
  }

  return (
    <>
      <div className="flex min-h-0 flex-1 flex-col">
        {/* Tabs */}
        {renderTabBar()}

        {/* Slot Grid */}
        {renderSlotArea()}
      </div>

      {/* Sound Selection Popup */}
      <AmbienceList
        isOpen={isAmbienceListOpen}
        sounds={sounds}
        onSelect={(sound) => {
          if (activeSlotIndex !== null && activeGroup) {
            updateSlot(activeSlotIndex, {
              relativeId: activeSlotIndex,
              sound,
              label: sound.title.replace(".ogg", ""),
              color: "#60a5fa",
            });
          }
          setIsAmbienceListOpen(false);
          setActiveSlotIndex(null);
        }}
        onClose={() => setIsAmbienceListOpen(false)}
      />
    </>
  );
}
