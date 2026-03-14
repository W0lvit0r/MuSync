// SoundboardSlotButton.tsx
import React from "react";
import {
  SoundboardTrackDTO,
  SoundboardSlotDTO,
} from "@/pages/MuSync/Dashboard/MusicTypes";

type Props = {
  index: number;
  slot:
    | SoundboardSlotDTO
    | {
        relativeId: number;
        label: string | null;
        sound: SoundboardTrackDTO | null;
        color: string | null;
      };
  onClick: (slot: SoundboardSlotDTO) => void;
  onContextMenu: (e: React.MouseEvent, index: number) => void;
  size?: number; // pixels optional
};

export default function SoundboardSlotButton({
  index,
  slot,
  onClick,
  onContextMenu,
  size = 100,
}: Props) {
  const bg = slot.color ?? "#ffffff";
  const hasSound = !!(slot as any).sound;

  return (
    <div className="flex flex-col items-center gap-2">
      <div
        role="button"
        tabIndex={0}
        key={index}
        onClick={() => onClick(slot)}
        onContextMenu={(e) => onContextMenu(e, index)}
        className={`flex cursor-pointer select-none items-center justify-center rounded-full border-[3px] border-black transition-all duration-75 active:translate-y-[2px]`}
        style={{
          width: size,
          height: size,
          backgroundColor: hasSound ? bg : "#ffffff",
          boxShadow: `
            0px 6px 12px rgba(0,0,0,0.65), 
            inset 0px -4px 0px rgba(0,0,0,0.6),
            inset 0px 4px 0px rgba(255,255,255,0.25)
        `,
        }}
        title={slot.label ?? "Right click to assign"}
      >
        {/* Icon area: you can swap icons based on slot.sound or a generic icon */}
        {hasSound ? (
          <div className="text-2xl font-bold text-black">
            {/* if you have per-file icons, render here */}
            🔔
          </div>
        ) : (
          <div className="h-10 w-10 rounded-full border border-gray-300 bg-white/80" />
        )}
      </div>

      <div className="text-center text-[20px] text-white/90">
        {slot.label ?? "Right click to set"}
      </div>
    </div>
  );
}
