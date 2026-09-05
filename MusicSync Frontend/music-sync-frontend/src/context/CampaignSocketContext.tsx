import {
  createContext,
  ReactNode,
  useCallback,
  useContext,
  useEffect,
  useState,
} from "react";
import * as campaignSocketService from "@/services/campaignSocketService";
import { getOnlinePlayers } from "@/services/presenceService";
import { OnlinePlayerDTO } from "@/types/PresenceTypes";
import { loadAuthData } from "@/utils/storage";
import FloatingPlayerBoard from "@/pages/Homepage/FloatingPlayerBoard";

export type BoardMode = "docked" | "floating" | "hidden";

interface CampaignSocketContextValue {
  players: OnlinePlayerDTO[];
  subscribe: (topic: string, cb: (msg: any) => void) => () => void;
  send: (destination: string, body: unknown) => void;
  boardMode: BoardMode;
  setBoardMode: (mode: BoardMode) => void;
}

const CampaignSocketContext =
  createContext<CampaignSocketContextValue | null>(null);

export function useCampaignSocket(): CampaignSocketContextValue {
  const ctx = useContext(CampaignSocketContext);
  if (!ctx) {
    throw new Error(
      "useCampaignSocket must be used within a CampaignSocketProvider",
    );
  }
  return ctx;
}

interface CampaignSocketProviderProps {
  campaignId: number;
  children: ReactNode;
}

export function CampaignSocketProvider({
  campaignId,
  children,
}: CampaignSocketProviderProps) {
  const [players, setPlayers] = useState<OnlinePlayerDTO[]>([]);
  const [boardMode, setBoardMode] = useState<BoardMode>("docked");

  useEffect(() => {
    if (Number.isNaN(campaignId)) return;

    let cancelled = false;
    let removeJoinHandler: (() => void) | null = null;

    campaignSocketService.connect(campaignId);

    async function init() {
      const auth = await loadAuthData();
      if (cancelled || !auth) return;

      // onConnected (not a one-shot) so a reconnect after a network blip
      // re-sends presence/join instead of leaving this user silently absent
      // from the players list.
      removeJoinHandler = campaignSocketService.onConnected(() => {
        if (!cancelled) {
          campaignSocketService.send(
            `/app/campaign/${campaignId}/presence/join`,
            { userId: auth.id },
          );
        }
      });

      try {
        const result = await getOnlinePlayers(campaignId, auth.id);
        if (!cancelled) setPlayers(result);
      } catch (err) {
        console.error("Failed to load online players:", err);
      }
    }

    init();

    const unsubscribePlayers = campaignSocketService.subscribe(
      `/topic/campaign/${campaignId}/players`,
      (msg: { players: OnlinePlayerDTO[] }) => {
        if (!cancelled) setPlayers(msg.players);
      },
    );

    return () => {
      cancelled = true;
      removeJoinHandler?.();
      unsubscribePlayers();
      campaignSocketService.send(
        `/app/campaign/${campaignId}/presence/leave`,
        {},
      );
      campaignSocketService.disconnect();
    };
  }, [campaignId]);

  useEffect(() => {
    function handleKeyDown(e: KeyboardEvent) {
      if ((e.ctrlKey || e.metaKey) && e.key.toLowerCase() === "p") {
        e.preventDefault();
        setBoardMode((prev) => (prev === "floating" ? prev : "floating"));
      }
    }
    window.addEventListener("keydown", handleKeyDown);
    return () => window.removeEventListener("keydown", handleKeyDown);
  }, []);

  const subscribe = useCallback(
    (topic: string, cb: (msg: any) => void) =>
      campaignSocketService.subscribe(topic, cb),
    [],
  );

  const send = useCallback(
    (destination: string, body: unknown) =>
      campaignSocketService.send(destination, body),
    [],
  );

  return (
    <CampaignSocketContext.Provider
      value={{ players, subscribe, send, boardMode, setBoardMode }}
    >
      {children}
      {boardMode === "floating" && (
        <FloatingPlayerBoard
          players={players}
          onClose={() => setBoardMode("hidden")}
          onPin={() => setBoardMode("docked")}
        />
      )}
    </CampaignSocketContext.Provider>
  );
}
