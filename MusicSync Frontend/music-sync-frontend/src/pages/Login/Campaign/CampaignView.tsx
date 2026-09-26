import { useEffect, useState } from "react";
import { getCampaigns, createCampaign, joinCampaign } from "@/services/campaignService";
import { CampaignDTO, JoinCampaignDTO } from "@/types/CampaignTypes";
import { Plus } from "lucide-react";
import CreateCampaignDialog from "./CreateCampaignDialog";
import { loadAuthData } from "../../../utils/storage";
import { useNavigate, Navigate } from "react-router-dom";
import JoinCampaignDialog from "./JoinCampaignDialog";

export default function CampaignView() {
  const [user, setUser] = useState<{ id: number; username: string } | null>(
    null,
  );
  const [campaigns, setCampaigns] = useState<CampaignDTO[]>([]);
  const [isCreateDialogOpen, setIsCreateDialogOpen] = useState(false);
  const [isJoinDialogOpen, setIsJoinDialogOpen] = useState(false);
  const [loading, setLoading] = useState(true);
  const navigate = useNavigate();

  const fetchUserAndCampaigns = async () => {
    try {
      const auth = await loadAuthData();

      if (!auth) {
        console.warn("⚠️ No auth data found, redirect to login maybe?");
        setLoading(false);
        return;
      }

      setUser({ id: auth.id, username: auth.username });

      const result = await getCampaigns(auth.id);
      setCampaigns(result);
    } catch (err) {
      console.error("❌ Failed to load campaigns:", err);
    } finally {
      setLoading(false);
    }
  };

  //TODO: Not working correctly yet
  useEffect(() => {
    fetchUserAndCampaigns();
  }, []);

  if (loading) {
    return (
      <div className="flex min-h-screen items-center justify-center text-gray-400">
        Loading your campaigns...
      </div>
    );
  }
  if (!loading && !user) {
    return <Navigate to="/login" replace />;
  }

  const owningStatus = (id: number) => {
    if (id === user?.id) {
      return "1";
    } else {
      return "0";
    }
  };

  return (
    <div className="min-h-screen bg-[#0B0B0B] p-8 text-[#EDEDED]">
      {/* Header */}
      <div className="mb-6 flex items-center justify-between border-b border-black pb-4">
        <h1 className="text-3xl tracking-wide">Your Campaigns</h1>
        <button
          onClick={() => setIsJoinDialogOpen(true)}
          className="flex items-center gap-2 border border-black bg-[#111111] px-4 py-2 text-[#EDEDED] shadow-[inset_0_-2px_0_rgba(0,0,0,0.6)] transition-colors hover:bg-[#1E1E1E]"
        >
          <Plus className="h-4 w-4" /> Join Campaign
        </button>
        <button
          onClick={() => setIsCreateDialogOpen(true)}
          className="flex items-center gap-2 border border-black bg-[#111111] px-4 py-2 text-[#EDEDED] shadow-[inset_0_-2px_0_rgba(0,0,0,0.6)] transition-colors hover:bg-[#1E1E1E]"
        >
          <Plus className="h-4 w-4" /> New Campaign
        </button>
      </div>

      {/* Campaign List */}
      <div className="grid grid-cols-1 gap-4 sm:grid-cols-2 md:grid-cols-3">
        {campaigns.map((c) => (
          <div
            key={c.id}
            onClick={() =>
              navigate(`/homepage/${c.id}/${owningStatus(c.ownerId)}`)
            }
            className="cursor-pointer border border-black bg-[#151515] p-4 shadow-[inset_0_1px_0_rgba(255,255,255,0.05),inset_0_-2px_0_rgba(0,0,0,0.7)] transition-colors hover:bg-[#1E1E1E]"
          >
            <div className="flex items-center justify-between">
              <span className="text-lg tracking-wide text-[#EDEDED]">
                {c.name}
              </span>
              {c.ownerId === user?.id && (
                <span className="text-sm text-yellow-400">👑</span>
              )}
            </div>
          </div>
        ))}
      </div>

      {/* Dialog */}
      <CreateCampaignDialog
        open={isCreateDialogOpen}
        onClose={() => setIsCreateDialogOpen(false)}
        onCreate={async (name, passcode) => {
          if (!user) {
            console.error("❌ Cannot create campaign without a user!");
            return;
          }

          const campaignDTO: CampaignDTO = {
            name,
            passcode,
            ownerId: user.id,
            userIds: [user.id],
            coOwnerIds: [],
          };

          await createCampaign(campaignDTO);
          await fetchUserAndCampaigns(); // 🔁 Refresh list
          setIsCreateDialogOpen(false);
        }}
      />

      {/* Dialog */}
      <JoinCampaignDialog
        open={isJoinDialogOpen}
        onClose={() => setIsJoinDialogOpen(false)}
        onJoin={async (passcode) => {
          if (!user) {
            console.error("❌ Cannot create campaign without a user!");
            return;
          }

          const joinCampaignDTO: JoinCampaignDTO = {
            userId: user.id,
            passcode: passcode,
          };

          await joinCampaign(joinCampaignDTO);
          await fetchUserAndCampaigns(); // 🔁 Refresh list
          setIsJoinDialogOpen(false);
        }}
      />
    </div>
  );
}
