import { useParams } from "react-router-dom";
import PotionCraftDMView from "./PotionCraftDMView";
import PotionCraftPlayerView from "./PotionCraftPlayerView";

export default function PotionCraftView() {
  const { campaignId, isOwner } = useParams<{
    campaignId: string;
    isOwner: string;
  }>();

  return isOwner === "1" ? (
    <PotionCraftDMView
      campaignId={Number(campaignId)}
      isOwner={isOwner ?? ""}
    />
  ) : (
    <PotionCraftPlayerView
      campaignId={Number(campaignId)}
      isOwner={isOwner ?? ""}
    />
  );
}
