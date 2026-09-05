import { useNavigate } from "react-router-dom";
import { useCampaignSocket } from "@/context/CampaignSocketContext";
import BrewTogetherPanel from "./TeamUp/BrewTogetherPanel";

interface PotionCraftDMViewProps {
  campaignId: number;
  isOwner: string;
}

export default function PotionCraftDMView({
  campaignId,
  isOwner,
}: PotionCraftDMViewProps) {
  const navigate = useNavigate();
  const { currentUserId } = useCampaignSocket();

  return (
    <div className="flex min-h-screen flex-col bg-[#0B0B0B] text-[#EDEDED]">
      <div className="flex items-center justify-between border-b border-[#1E1E1E] px-8 py-5">
        <div>
          <h1 className="text-2xl tracking-wide">PotionCraft</h1>
          <p className="mt-0.5 text-sm text-gray-500">
            Campaign #{campaignId}
          </p>
        </div>
        <button
          onClick={() => navigate(`/homepage/${campaignId}/${isOwner}`)}
          className="border border-[#2A2A2A] bg-[#111111] px-4 py-2 text-sm tracking-wide text-gray-400 transition hover:bg-[#1A1A1A]"
        >
          Back
        </button>
      </div>

      <div className="flex-1 p-8">
        {currentUserId === null ? (
          <p className="text-gray-600">Loading...</p>
        ) : (
          <BrewTogetherPanel campaignId={campaignId} dmUserId={currentUserId} />
        )}
      </div>
    </div>
  );
}
