import { useParams } from "react-router-dom";
import PotionCraftPlayerView from "./PotionCraftPlayerView";

export default function PotionCraftView() {
  const { campaignId, isOwner } = useParams<{
    campaignId: string;
    isOwner: string;
  }>();

  // DM view intentionally deferred (see PotionCraftDMView.tsx and the FE-2
  // plan's Global Constraints). Once it's built, branch here the same way
  // DashboardViewWrapper does:
  //   isOwner === "1"
  //     ? <PotionCraftDMView campaignId={Number(campaignId)} />
  //     : <PotionCraftPlayerView campaignId={Number(campaignId)} isOwner={isOwner ?? ""} />
  return (
    <PotionCraftPlayerView
      campaignId={Number(campaignId)}
      isOwner={isOwner ?? ""}
    />
  );
}
