import { useNavigate } from "react-router-dom";

interface SchedulingDMViewProps {
  campaignId: number;
  isOwner: string;
}

export default function SchedulingDMView({
  campaignId,
  isOwner,
}: SchedulingDMViewProps) {
  const navigate = useNavigate();

  return (
    <div className="flex min-h-screen flex-col bg-[#0B0B0B] text-[#EDEDED]">
      <div className="flex items-center justify-between border-b border-[#1E1E1E] px-8 py-5">
        <div>
          <h1 className="text-2xl tracking-wide">Scheduling</h1>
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

      <div className="flex flex-1 items-center justify-center">
        <p className="text-gray-600">Coming soon.</p>
      </div>
    </div>
  );
}
