import { useNavigate } from "react-router-dom";
import { useConsentSheetPlayerData } from "@/hooks/useConsentSheetPlayerData";
import TopicSelectorRow from "./TopicSelectorRow";

interface ConsentSheetPlayerViewProps {
  campaignId: number;
  isOwner: string;
}

export default function ConsentSheetPlayerView({
  campaignId,
  isOwner,
}: ConsentSheetPlayerViewProps) {
  const navigate = useNavigate();
  const {
    entries,
    loading,
    error,
    saving,
    saveError,
    saveSuccess,
    selectColor,
    save,
  } = useConsentSheetPlayerData(campaignId);

  return (
    <div className="flex min-h-screen flex-col bg-[#0B0B0B] text-[#EDEDED]">
      <div className="flex items-center justify-between border-b border-[#1E1E1E] px-8 py-5">
        <div>
          <h1 className="text-2xl tracking-wide">Consent Sheet</h1>
          <p className="mt-0.5 text-sm text-gray-500">Campaign #{campaignId}</p>
        </div>
        <button
          onClick={() => navigate(`/homepage/${campaignId}/${isOwner}`)}
          className="border border-[#2A2A2A] bg-[#111111] px-4 py-2 text-sm tracking-wide text-gray-400 transition hover:bg-[#1A1A1A]"
        >
          Back
        </button>
      </div>

      {loading ? (
        <div className="flex flex-1 items-center justify-center">
          <p className="text-gray-600">Loading...</p>
        </div>
      ) : error ? (
        <div className="flex flex-1 items-center justify-center">
          <p className="text-red-500">{error}</p>
        </div>
      ) : entries.length === 0 ? (
        <div className="flex flex-1 items-center justify-center">
          <p className="text-sm text-gray-500">
            No topics yet — your DM hasn&apos;t set up this campaign&apos;s
            consent sheet.
          </p>
        </div>
      ) : (
        <>
          <div className="flex-1">
            {entries.map((entry) => (
              <TopicSelectorRow
                key={entry.topicId}
                entry={entry}
                onSelect={(color) => selectColor(entry.topicId, color)}
              />
            ))}
          </div>

          <div className="flex items-center justify-end gap-4 border-t border-[#1E1E1E] px-8 py-5">
            {saveError && <p className="text-sm text-red-500">{saveError}</p>}
            {saveSuccess && !saveError && (
              <p className="text-sm text-green-500">Saved.</p>
            )}
            <button
              onClick={save}
              disabled={saving}
              className="border border-[#2A2A2A] bg-[#151515] px-6 py-2 text-sm tracking-wide text-[#EDEDED] transition hover:bg-[#1E1E1E] disabled:cursor-not-allowed disabled:opacity-40"
            >
              {saving ? "Saving..." : "Save"}
            </button>
          </div>
        </>
      )}
    </div>
  );
}
