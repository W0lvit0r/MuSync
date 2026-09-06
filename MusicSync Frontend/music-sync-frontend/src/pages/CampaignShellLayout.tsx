import { useEffect } from "react";
import { Navigate, Outlet, useNavigate, useParams } from "react-router-dom";
import { CampaignSocketProvider } from "@/context/CampaignSocketContext";

interface CampaignShellLayoutProps {
  auth: unknown;
}

export default function CampaignShellLayout({
  auth,
}: CampaignShellLayoutProps) {
  const { campaignId, isOwner } = useParams<{
    campaignId: string;
    isOwner: string;
  }>();
  const navigate = useNavigate();

  useEffect(() => {
    function handleKeyDown(event: KeyboardEvent) {
      if (event.ctrlKey && event.key.toLowerCase() === "n") {
        event.preventDefault();
        navigate(`/notes/${campaignId}/${isOwner}`);
      }
    }

    window.addEventListener("keydown", handleKeyDown);
    return () => window.removeEventListener("keydown", handleKeyDown);
  }, [campaignId, isOwner, navigate]);

  if (!auth) {
    return <Navigate to="/login" replace />;
  }

  return (
    <CampaignSocketProvider campaignId={Number(campaignId)}>
      <Outlet />
    </CampaignSocketProvider>
  );
}
