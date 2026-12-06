interface Props {
  open: boolean;
  phase: "music" | "ambience" | "soundboard" | "done";
  completed: number;
  total: number;
}

export default function DownloadProgressModal({
  open,
  phase,
  completed,
  total,
}: Props) {
  if (!open) return null;

  const percent = total > 0 ? Math.round((completed / total) * 100) : 0;

  const phaseText = {
    music: "Downloading music files",
    ambience: "Downloading ambience files",
    soundboard: "Downloading soundboard files",
    done: "Finalizing",
  }[phase];

  return (
    <div className="fixed inset-0 z-50 flex items-center justify-center bg-black/80">
      <div className="w-[420px] border border-black bg-[#151515] p-6 shadow-[inset_0_1px_0_rgba(255,255,255,0.05)]">
        <h2 className="mb-4 text-lg tracking-wide text-[#EDEDED]">
          Preparing audio files
        </h2>

        {/* Progress bar */}
        <div className="mb-3 h-3 w-full border border-black bg-[#0B0B0B]">
          <div
            className="h-full bg-indigo-600 transition-all duration-200"
            style={{ width: `${percent}%` }}
          />
        </div>

        {/* Text */}
        <div className="text-sm tracking-wide text-gray-400">
          {phaseText}
          {phase !== "done" && (
            <>
              … ({completed} of {total})
            </>
          )}
        </div>

        <div className="mt-2 text-xs text-gray-500">{percent}%</div>
      </div>
    </div>
  );
}
