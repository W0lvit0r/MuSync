import { useParams } from "react-router-dom";
import ConsentSheetDMView from "./ConsentSheetDMView";
import ConsentSheetPlayerView from "./ConsentSheetPlayerView";

export default function ConsentSheetView() {
  const { campaignId, isOwner } = useParams<{
    campaignId: string;
    isOwner: string;
  }>();

  const owningStatus = isOwner === "1";

  return owningStatus ? (
    <ConsentSheetDMView
      campaignId={Number(campaignId)}
      isOwner={isOwner ?? ""}
    />
  ) : (
    <ConsentSheetPlayerView
      campaignId={Number(campaignId)}
      isOwner={isOwner ?? ""}
    />
  );
}
