import { useNavigate, useParams } from "react-router-dom";
import { useCampaignSocket } from "@/context/CampaignSocketContext";
import PlayerBoardPanel from "./PlayerBoardPanel";

export default function HomepageView() {
  const { campaignId, isOwner } = useParams<{
    campaignId: string;
    isOwner: string;
  }>();

  const navigate = useNavigate();
  const { players, boardMode, setBoardMode } = useCampaignSocket();

  const buttons: {
    label: string;
    active: boolean;
    onClick?: () => void;
  }[] = [
    {
      label: "Notes",
      active: true,
      onClick: () => navigate(`/notes/${campaignId}/${isOwner}`),
    },
    { label: "folgt", active: false },
    isOwner === "1"
      ? {
          label: "DM-Space",
          active: true,
          onClick: () => navigate(`/dm-space/${campaignId}/${isOwner}`),
        }
      : { label: "folgt", active: false },
    {
      label: "Inventory",
      active: true,
      onClick: () => navigate(`/inventory/${campaignId}/${isOwner}`),
    },
    {
      label: "MuSync",
      active: true,
      onClick: () => navigate(`/musync/dashboard/${campaignId}/${isOwner}`),
    },
    {
      label: "PotionCraft",
      active: true,
      onClick: () => navigate(`/potioncraft/${campaignId}/${isOwner}`),
    },
    {
      label: "Scheduling",
      active: true,
      onClick: () => navigate(`/scheduling/${campaignId}/${isOwner}`),
    },
    {
      label: "Consent Sheets",
      active: true,
      onClick: () => navigate(`/consentsheets/${campaignId}/${isOwner}`),
    },
    {
      label: "Character Sheet",
      active: true,
      onClick: () => navigate(`/charactersheet/${campaignId}/${isOwner}`),
    },
  ];

  return (
    <div className="flex min-h-screen items-center justify-center bg-[#0B0B0B] text-[#EDEDED]">
      <div className="flex w-full max-w-[1200px] items-start justify-center gap-10 px-6">
        {boardMode === "docked" && (
          <PlayerBoardPanel
            players={players}
            onUnpin={() => setBoardMode("floating")}
          />
        )}

        <div className="w-full max-w-[900px]">
          {/* Title */}
          <h1 className="mb-2 text-center text-4xl tracking-wide">
            Placeholder name (Cooler Name folgt)
          </h1>

          {/* Subtitle */}
          <h2 className="mb-10 text-center text-lg text-gray-400">
            Welcome User
          </h2>

          {/* Button Grid */}
          <div className="grid grid-cols-3 place-items-center gap-6">
            {buttons.map((btn, index) => {
              if (!btn.active) {
                return (
                  <button
                    key={index}
                    disabled
                    className="h-44 w-44 border border-black bg-[#111111] text-white opacity-60 shadow-[inset_0_2px_4px_rgba(0,0,0,0.8)]"
                  >
                    folgt
                  </button>
                );
              }

              return (
                <button
                  key={index}
                  onClick={btn.onClick}
                  className="h-44 w-44 border border-black bg-[#151515] text-center text-2xl tracking-wide text-white shadow-[inset_0_1px_0_rgba(255,255,255,0.05),inset_0_-2px_0_rgba(0,0,0,0.7)] transition hover:bg-[#1E1E1E] hover:shadow-[inset_0_1px_0_rgba(255,255,255,0.08)]"
                >
                  {btn.label}
                </button>
              );
            })}
          </div>
        </div>
      </div>
    </div>
  );
}
