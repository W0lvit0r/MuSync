import { Navigate, useNavigate, useParams } from "react-router-dom";

export default function DmSpaceView() {
  const { campaignId, isOwner } = useParams<{
    campaignId: string;
    isOwner: string;
  }>();
  const navigate = useNavigate();

  if (isOwner !== "1") {
    return <Navigate to={`/homepage/${campaignId}/${isOwner}`} replace />;
  }

  const tiles: { label: string; active: boolean; onClick?: () => void }[] = [
    {
      label: "Classes",
      active: true,
      onClick: () => navigate(`/dm-space/${campaignId}/${isOwner}/classes`),
    },
    {
      label: "Spells",
      active: true,
      onClick: () => navigate(`/dm-space/${campaignId}/${isOwner}/spells`),
    },
    {
      label: "Subclasses",
      active: true,
      onClick: () => navigate(`/dm-space/${campaignId}/${isOwner}/subclasses`),
    },
    {
      label: "Species",
      active: true,
      onClick: () => navigate(`/dm-space/${campaignId}/${isOwner}/species`),
    },
    {
      label: "Feats",
      active: true,
      onClick: () => navigate(`/dm-space/${campaignId}/${isOwner}/feats`),
    },
    {
      label: "Backgrounds",
      active: true,
      onClick: () => navigate(`/dm-space/${campaignId}/${isOwner}/backgrounds`),
    },
  ];

  return (
    <div className="flex min-h-screen flex-col bg-[#0B0B0B] text-[#EDEDED]">
      <div className="flex items-center justify-between border-b border-[#1E1E1E] px-8 py-5">
        <div>
          <h1 className="text-2xl tracking-wide">DM-Space</h1>
          <p className="mt-0.5 text-sm text-gray-500">
            Campaign #{campaignId} &middot; DM-only tools
          </p>
        </div>
        <button
          onClick={() => navigate(`/homepage/${campaignId}/${isOwner}`)}
          className="border border-[#2A2A2A] bg-[#111111] px-4 py-2 text-sm tracking-wide text-gray-400 transition hover:bg-[#1A1A1A]"
        >
          Back
        </button>
      </div>

      <div className="flex flex-1 items-start justify-center pt-16">
        <div className="grid grid-cols-3 place-items-center gap-6">
          {tiles.map((tile, index) =>
            tile.active ? (
              <button
                key={index}
                onClick={tile.onClick}
                className="h-44 w-44 border border-black bg-[#151515] text-center text-2xl tracking-wide text-white shadow-[inset_0_1px_0_rgba(255,255,255,0.05),inset_0_-2px_0_rgba(0,0,0,0.7)] transition hover:bg-[#1E1E1E] hover:shadow-[inset_0_1px_0_rgba(255,255,255,0.08)]"
              >
                {tile.label}
              </button>
            ) : (
              <button
                key={index}
                disabled
                className="h-44 w-44 border border-black bg-[#111111] text-white opacity-60 shadow-[inset_0_2px_4px_rgba(0,0,0,0.8)]"
              >
                folgt
              </button>
            ),
          )}
        </div>
      </div>
    </div>
  );
}
