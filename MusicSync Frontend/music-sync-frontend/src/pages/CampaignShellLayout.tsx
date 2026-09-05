import { Navigate, Outlet, useParams } from "react-router-dom";
import { CampaignSocketProvider } from "@/context/CampaignSocketContext";

interface CampaignShellLayoutProps {
  auth: unknown;
}

export default function CampaignShellLayout({
  auth,
}: CampaignShellLayoutProps) {
  const { campaignId } = useParams<{ campaignId: string }>();

  if (!auth) {
    return <Navigate to="/login" replace />;
  }

  return (
    <CampaignSocketProvider campaignId={Number(campaignId)}>
      <Outlet />
    </CampaignSocketProvider>
  );
}
