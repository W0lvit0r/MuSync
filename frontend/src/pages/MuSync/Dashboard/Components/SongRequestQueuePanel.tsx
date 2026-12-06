import { useEffect, useState } from "react";
import { useCampaignSocket } from "@/context/CampaignSocketContext";
import {
  declineSongRequest,
  getSongRequests,
  playSongRequest,
} from "@/services/songRequestService";
import { SongRequestDTO } from "@/types/SongRequestTypes";
import { loadAuthData } from "@/utils/storage";

interface SongRequestQueuePanelProps {
  campaignId: number;
}

export default function SongRequestQueuePanel({
  campaignId,
}: SongRequestQueuePanelProps) {
  const { subscribe } = useCampaignSocket();
  const [dmUserId, setDmUserId] = useState<number | null>(null);
  const [requests, setRequests] = useState<SongRequestDTO[]>([]);
  const [error, setError] = useState<string | null>(null);
  const [busyId, setBusyId] = useState<number | null>(null);

  useEffect(() => {
    let cancelled = false;

    async function load() {
      const auth = await loadAuthData();
      if (cancelled || !auth) return;
      setDmUserId(auth.id);

      try {
        const result = await getSongRequests(campaignId, auth.id);
        if (!cancelled) setRequests(result);
      } catch (err) {
        console.error("Failed to load song requests:", err);
        if (!cancelled) setError("Failed to load song requests.");
      }
    }

    load();

    return () => {
      cancelled = true;
    };
  }, [campaignId]);

  useEffect(() => {
    const unsubscribe = subscribe(
      `/topic/campaign/${campaignId}/song-requests`,
      (msg: { requests: SongRequestDTO[] }) => {
        setRequests(msg.requests);
      },
    );
    return unsubscribe;
  }, [campaignId, subscribe]);

  async function handleDecline(requestId: number) {
    if (dmUserId === null) return;
    setBusyId(requestId);
    setError(null);
    try {
      await declineSongRequest(campaignId, requestId, dmUserId);
    } catch (err) {
      console.error("Failed to decline song request:", err);
      setError("Failed to decline song request.");
    } finally {
      setBusyId(null);
    }
  }

  async function handlePlay(requestId: number) {
    if (dmUserId === null) return;
    setBusyId(requestId);
    setError(null);
    try {
      await playSongRequest(campaignId, requestId, dmUserId);
    } catch (err) {
      console.error("Failed to play song request:", err);
      setError("Failed to play song request.");
    } finally {
      setBusyId(null);
    }
  }

  return (
    <div className="flex h-full flex-col">
      <div className="border-b-2 border-black bg-[#1E1E1E] py-3 text-center text-3xl tracking-wide text-[#EDEDED] shadow-[inset_0_-1px_0_rgba(0,0,0,0.8)]">
        Song Requests
      </div>
      <div className="flex-1 overflow-y-auto bg-[#151515] p-3">
        {error && <p className="mb-2 text-sm text-red-400">{error}</p>}
        {requests.length === 0 ? (
          <p className="text-sm text-gray-500">No pending requests.</p>
        ) : (
          <div className="flex flex-col gap-2">
            {requests.map((request) => (
              <div
                key={request.id}
                className="flex items-center justify-between border border-black bg-[#111111] px-3 py-2"
              >
                <div>
                  <p className="text-sm text-[#EDEDED]">{request.title}</p>
                  <p className="text-xs text-gray-500">
                    {request.artist ?? "Unknown artist"} &middot; requested by{" "}
                    {request.requestedByName}
                  </p>
                </div>
                <div className="flex shrink-0 gap-2">
                  <button
                    onClick={() => handleDecline(request.id)}
                    disabled={busyId === request.id}
                    className="border border-black bg-[#151515] px-3 py-1 text-xs text-gray-400 transition hover:bg-[#1E1E1E] disabled:opacity-40"
                  >
                    Decline
                  </button>
                  <button
                    onClick={() => handlePlay(request.id)}
                    disabled={busyId === request.id}
                    className="border border-black bg-[#151515] px-3 py-1 text-xs text-[#EDEDED] transition hover:bg-[#1E1E1E] disabled:opacity-40"
                  >
                    Play
                  </button>
                </div>
              </div>
            ))}
          </div>
        )}
      </div>
    </div>
  );
}
