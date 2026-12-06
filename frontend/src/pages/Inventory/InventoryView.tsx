import { useParams } from "react-router-dom";
import InventoryDMView from "./InventoryDMView";
import InventoryPlayerView from "./InventoryPlayerView";

export default function InventoryView() {
  const { campaignId, isOwner } = useParams<{
    campaignId: string;
    isOwner: string;
  }>();

  const owningStatus = isOwner === "1";

  return owningStatus ? (
    <InventoryDMView
      campaignId={Number(campaignId)}
      isOwner={isOwner ?? ""}
    />
  ) : (
    <InventoryPlayerView
      campaignId={Number(campaignId)}
      isOwner={isOwner ?? ""}
    />
  );
}
