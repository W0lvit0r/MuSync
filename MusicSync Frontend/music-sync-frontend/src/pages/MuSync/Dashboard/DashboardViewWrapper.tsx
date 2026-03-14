import { useParams } from "react-router-dom";
import DashboardView from "./DashboardView";
import PlayerDashboardView from "./PlayerDashboardView";

export default function DashboardViewWrapper() {
  const { campaignId, isOwner } = useParams<{
    campaignId: string;
    isOwner: string;
  }>();

  const owningStatus = isOwner?.length == 1 && isOwner[0] === "1";

  return (
    <div>
      {owningStatus ? (
        <DashboardView campaignId={Number(campaignId)} />
      ) : (
        <PlayerDashboardView campaignId={Number(campaignId)} />
      )}
    </div>
  );
}
