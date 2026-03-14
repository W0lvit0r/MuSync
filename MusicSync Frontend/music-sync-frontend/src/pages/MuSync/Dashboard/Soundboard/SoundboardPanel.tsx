import {
  SoundboardTrackDTO,
  SoundboardGroupDTO,
  SoundboardSlotDTO,
} from "@/pages/MuSync/Dashboard/MusicTypes";
import { useState } from "react";
import SoundboardList from "./SoundboardList";
import { useSoundboardGroups } from "./useSoundboardGroups"; // <-- your new hook
import SoundboardSlotButton from "./SoundboardSlotButton";
import { SoundboardTab } from "./SoundboardTab";
import { SoundboardNowPlayingBar } from "./SoundboardNowPlayingBar";
import { useSoundboardMultiAudio } from "../Websocket/useSoundboardMultiAudio";
import saveIcon from "@/assets/floppy-disk.png";

interface SoundboardPanelProps {
  campaignId: number;
  sounds: SoundboardTrackDTO[];
  onPlay: (sound: SoundboardTrackDTO) => void;
  soundboardPlayer: ReturnType<typeof useSoundboardMultiAudio>;
}

export function SoundboardPanel({
  campaignId,
  sounds,
  onPlay,
  soundboardPlayer,
}: SoundboardPanelProps) {
  const {
    groups,
    activeGroup,
    activeGroupId,
    createGroup,
    saveGroup,
    updateSlot,
    setActiveGroupId,
  } = useSoundboardGroups(campaignId);

  const [isSoundboardListOpen, setIsSoundboardListOpen] = useState(false);
  const [activeSlotIndex, setActiveSlotIndex] = useState<number | null>(null);

  const handleRightClick = (e: React.MouseEvent, index: number) => {
    e.preventDefault();
    setActiveSlotIndex(index);
    setIsSoundboardListOpen(true);
  };

  const playSlot = (slot: SoundboardSlotDTO) => {
    if (slot.sound) onPlay(slot.sound);
  };

  function loadSlots(activeGroup: SoundboardGroupDTO) {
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
          <div className="flex h-[80px] justify-end border-t border-black">
            <SoundboardNowPlayingBar soundboardPlayer={soundboardPlayer} />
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

  function renderGrid(activeGroup: SoundboardGroupDTO) {
    const gridSlots = loadSlots(activeGroup);

    return (
      <div className="grid grid-cols-3 justify-items-center gap-8">
        {gridSlots.map((slot, index) => (
          <SoundboardSlotButton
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

  function renderTab(g: SoundboardGroupDTO) {
    return (
      <div className="flex-1 border-b border-black">
        <SoundboardTab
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
      <div className="border-b-1 flex border-black bg-[#0B0B0B]">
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
      <SoundboardList
        isOpen={isSoundboardListOpen}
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
          setIsSoundboardListOpen(false);
          setActiveSlotIndex(null);
        }}
        onClose={() => setIsSoundboardListOpen(false)}
      />
    </>
  );
}
