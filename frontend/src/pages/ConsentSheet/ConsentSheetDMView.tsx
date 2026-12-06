import { useNavigate } from "react-router-dom";
import { useConsentSummaryData } from "@/hooks/useConsentSummaryData";
import ConsentItemEditor from "./ConsentItemEditor";
import {
  CONSENT_COLOR_SEVERITY,
  ConsentColor,
} from "@/types/ConsentSheetTypes";

interface ConsentSheetDMViewProps {
  campaignId: number;
  isOwner: string;
}

const BADGE_STYLES: Record<ConsentColor, string> = {
  GREEN: "border-green-700 bg-green-900/60 text-green-300",
  YELLOW: "border-yellow-700 bg-yellow-900/60 text-yellow-300",
  RED: "border-red-700 bg-red-900/60 text-red-300",
};

export default function ConsentSheetDMView({
  campaignId,
  isOwner,
}: ConsentSheetDMViewProps) {
  const navigate = useNavigate();
  const { summary, loading, error, refresh } = useConsentSummaryData(campaignId);

  const sorted = [...summary].sort((a, b) => {
    const bySeverity =
      CONSENT_COLOR_SEVERITY[b.worst] - CONSENT_COLOR_SEVERITY[a.worst];
    return bySeverity !== 0
      ? bySeverity
      : a.topicName.localeCompare(b.topicName);
  });

  return (
    <div className="flex min-h-screen flex-col bg-[#0B0B0B] text-[#EDEDED]">
      <div className="flex items-center justify-between border-b border-[#1E1E1E] px-8 py-5">
        <div>
          <h1 className="text-2xl tracking-wide">Consent Sheet</h1>
          <p className="mt-0.5 text-sm text-gray-500">
            Campaign #{campaignId} &middot; DM view
          </p>
        </div>
        <button
          onClick={() => navigate(`/homepage/${campaignId}/${isOwner}`)}
          className="border border-[#2A2A2A] bg-[#111111] px-4 py-2 text-sm tracking-wide text-gray-400 transition hover:bg-[#1A1A1A]"
        >
          Back
        </button>
      </div>

      <ConsentItemEditor campaignId={campaignId} onItemsChanged={refresh} />

      <div className="px-8 pt-6">
        <h2 className="text-sm tracking-wide text-[#EDEDED]">Answers</h2>
      </div>

      {loading ? (
        <div className="flex flex-1 items-center justify-center">
          <p className="text-gray-600">Loading...</p>
        </div>
      ) : error ? (
        <div className="flex flex-1 items-center justify-center">
          <p className="text-red-500">{error}</p>
        </div>
      ) : sorted.length === 0 ? (
        <div className="flex flex-1 items-center justify-center">
          <p className="text-sm text-gray-500">
            No topics have been flagged — everyone's comfortable with everything
            so far.
          </p>
        </div>
      ) : (
        <div className="flex-1">
          {sorted.map((topic) => (
            <div
              key={topic.topicId}
              className="flex items-center justify-between border-b border-[#1E1E1E] px-8 py-4"
            >
              <p className="text-sm text-[#EDEDED]">{topic.topicName}</p>
              <div className="flex items-center gap-4">
                <span className="text-xs text-gray-500">
                  {topic.counts.green}G &middot; {topic.counts.yellow}Y &middot;{" "}
                  {topic.counts.red}R
                </span>
                <span
                  className={`border px-3 py-1 text-xs tracking-wide ${BADGE_STYLES[topic.worst]}`}
                >
                  {topic.worst}
                </span>
              </div>
            </div>
          ))}
        </div>
      )}
    </div>
  );
}
