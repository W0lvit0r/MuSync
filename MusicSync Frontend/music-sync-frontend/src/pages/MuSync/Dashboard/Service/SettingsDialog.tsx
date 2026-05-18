import { useEffect, useState } from "react";
import crossIcon from "@/assets/cross.png";
import syncIcon from "@/assets/sync.png";
import { SettingsDTO } from "@/types/SettingsTypes";
import { ObsidianToggle } from "../Components/ObsidianToggle";

interface SettingsDialogProps {
  open: boolean;
  campaignId: number;
  initialState: SettingsDTO | undefined;
  onSubmit: (settings: SettingsDTO) => void;
  onClose: () => void;
  onSync: (settings: SettingsDTO) => void;
}

export default function SettingsDialog({
  open,
  initialState,
  onClose,
  onSubmit,
  onSync,
}: SettingsDialogProps) {
  const [campaignName, setCampaignName] = useState<string>(
    initialState?.campaignName || "",
  );
  const [localMode, setLocalMode] = useState<boolean>(
    initialState?.localMode || false,
  );

  const [error, setError] = useState<string>("");

  useEffect(() => {
    if (open) {
      setCampaignName(initialState?.campaignName || "");
      setLocalMode(initialState?.localMode || false);
    }
  }, [open, initialState]);

  if (!open) return null;

  const handleSubmit = () => {
    if (!campaignName.trim()) {
      setError("Campaign name can't be empty");
      return;
    }

    const settings: SettingsDTO = {
      campaignName: campaignName,
      localMode: localMode,
    };

    onSubmit(settings);
  };

  const handleSync = async () => {
    if (!campaignName.trim()) {
      setError("Campaign name can't be empty");
      return;
    }
    const settings: SettingsDTO = {
      campaignName: campaignName,
      localMode: localMode,
    };
    onSync(settings);
  };

  return (
    <div className="fixed inset-0 z-50 flex items-center justify-center bg-black/70">
      <div className="flex h-[60vh] w-[900px] flex-col border border-black bg-[#151515] shadow-[inset_0_1px_0_rgba(255,255,255,0.05)]">
        {/* Header */}
        <div className="flex items-center justify-between border-b border-black bg-[#1E1E1E] px-6 py-3 text-[#EDEDED] shadow-[inset_0_-2px_0_rgba(0,0,0,0.7)]">
          <h2 className="text-xl tracking-wide">Settings</h2>
          <button
            onClick={onClose}
            className="border border-black bg-[#111111] px-4 py-1 shadow-[inset_0_-2px_0_rgba(0,0,0,0.6)] hover:bg-[#1E1E1E]"
          >
            <img
              src={crossIcon}
              alt="Back"
              className="pointer-events-none h-7 w-7 brightness-125 contrast-125 drop-shadow-[0_0_1px_rgba(255,255,255,0.8)] invert"
            />
          </button>
        </div>

        {/* Footer */}
        <div className="flex items-center gap-4 border-t border-black p-4">
          <input
            className="flex-1 border border-black bg-[#0B0B0B] px-3 py-2 text-[#EDEDED]"
            placeholder="Playlist name..."
            value={campaignName}
            onChange={(e) => setCampaignName(e.target.value)}
          />
        </div>

        <div>
          <ObsidianToggle
            label="Set Local Mode"
            description="You will be able to use your own files. (make sure your players have them aswell)"
            checked={localMode}
            onChange={setLocalMode}
            disabled={localMode}
          />
          <button
            onClick={() => handleSync()}
            className="border border-black bg-[#111111] px-4 py-1 shadow-[inset_0_-2px_0_rgba(0,0,0,0.6)] hover:bg-[#1E1E1E]"
          >
            <img
              src={syncIcon}
              alt="Sync"
              className="pointer-events-none h-7 w-7 brightness-125 contrast-125 drop-shadow-[0_0_1px_rgba(255,255,255,0.8)] invert"
            />
          </button>
        </div>

        <button
          onClick={handleSubmit}
          className="border border-black bg-[#111111] px-6 py-2 text-white shadow-[inset_0_-2px_0_rgba(0,0,0,0.6)] hover:bg-[#1E1E1E]"
        >
          SAVE
        </button>

        {error && (
          <div className="mb-4 border border-red-900 bg-[#220000] px-3 py-2 text-sm text-red-400">
            {error}
          </div>
        )}
      </div>
    </div>
  );
}
