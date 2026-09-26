import { useState } from "react";

interface Props {
  open: boolean;
  onClose: () => void;
  onCreate: (name: string, passcode: string) => void;
}

export default function CreateCampaignDialog({
  open,
  onClose,
  onCreate,
}: Props) {
  const [name, setName] = useState("");
  const [passcode, setPasscode] = useState("");
  const [error, setError] = useState<string | null>(null);

  if (!open) return null;

  const handleSubmit = async () => {
    if (!name.trim() || !passcode.trim()) {
      setError("Passcode must not be empty.");
      return;
    }

    try {
      await onCreate(name, passcode);
      setError(null);
      setName("");
      setPasscode("");
      onClose();
    } catch (err: any) {
      if (err.response?.data?.message) {
        setError(err.response.data.message);
      } else {
        setError("Failed to create campaign. Please try again.");
      }
    }
  };

  return (
    <div className="fixed inset-0 z-50 flex items-center justify-center bg-black/70">
      <div className="w-full max-w-md border border-black bg-[#151515] p-6 shadow-[inset_0_1px_0_rgba(255,255,255,0.05)]">
        <h2 className="mb-4 text-xl tracking-wide text-[#EDEDED]">
          Create New Campaign
        </h2>

        <input
          type="text"
          placeholder="Campaign name"
          className="mb-4 w-full border border-black bg-[#111111] px-3 py-2 text-[#EDEDED] shadow-[inset_0_1px_0_rgba(255,255,255,0.05)] outline-none focus:bg-[#1A1A1A]"
          value={name}
          onChange={(e) => setName(e.target.value)}
        />

        <input
          type="text"
          placeholder="Campaign passcode"
          className="mb-6 w-full border border-black bg-[#111111] px-3 py-2 text-[#EDEDED] shadow-[inset_0_1px_0_rgba(255,255,255,0.05)] outline-none focus:bg-[#1A1A1A]"
          value={passcode}
          onChange={(e) => setPasscode(e.target.value)}
        />

        {error && (
          <div className="mb-4 border border-red-900 bg-[#220000] px-3 py-2 text-sm text-red-400 shadow-[inset_0_1px_0_rgba(255,255,255,0.05)]">
            {error}
          </div>
        )}

        <div className="flex justify-end gap-2">
          <button
            onClick={onClose}
            className="border border-black bg-[#111111] px-4 py-2 text-[#EDEDED] shadow-[inset_0_-2px_0_rgba(0,0,0,0.6)] hover:bg-[#1E1E1E]"
          >
            Cancel
          </button>

          <button
            onClick={() => handleSubmit()}
            className="border border-black bg-[#1E1E1E] px-4 py-2 text-[#EDEDED] shadow-[inset_0_-2px_0_rgba(0,0,0,0.6)] hover:bg-[#2A2A2A]"
          >
            Create
          </button>
        </div>
      </div>
    </div>
  );
}
