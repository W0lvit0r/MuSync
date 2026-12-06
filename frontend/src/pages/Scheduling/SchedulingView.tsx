import { useParams } from "react-router-dom";
import SchedulingDMView from "./SchedulingDMView";
import SchedulingPlayerView from "./SchedulingPlayerView";

export default function SchedulingView() {
  const { campaignId, isOwner } = useParams<{
    campaignId: string;
    isOwner: string;
  }>();

  const owningStatus = isOwner === "1";

  return owningStatus ? (
    <SchedulingDMView campaignId={Number(campaignId)} isOwner={isOwner ?? ""} />
  ) : (
    <SchedulingPlayerView
      campaignId={Number(campaignId)}
      isOwner={isOwner ?? ""}
    />
  );
}
