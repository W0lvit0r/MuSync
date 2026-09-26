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
import { TeamUpSessionDTO } from "@/types/TeamUpTypes";
import { loadAuthData } from "@/utils/storage";
import FloatingPlayerBoard from "@/pages/Homepage/FloatingPlayerBoard";
import TeamUpModal from "@/pages/PotionCraft/TeamUp/TeamUpModal";

export type BoardMode = "docked" | "floating" | "hidden";

interface CampaignSocketContextValue {
  players: OnlinePlayerDTO[];
  currentUserId: number | null;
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
  const [currentUserId, setCurrentUserId] = useState<number | null>(null);
  const [boardMode, setBoardMode] = useState<BoardMode>("docked");
  const [teamUpSession, setTeamUpSession] = useState<TeamUpSessionDTO | null>(
    null,
  );

  useEffect(() => {
    if (Number.isNaN(campaignId)) return;

    let cancelled = false;
    let removeJoinHandler: (() => void) | null = null;

    campaignSocketService.connect(campaignId);

    async function init() {
      const auth = await loadAuthData();
      if (cancelled || !auth) return;
      setCurrentUserId(auth.id);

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

    const unsubscribeTeamUp = campaignSocketService.subscribe(
      `/topic/campaign/${campaignId}/teamup`,
      (msg: TeamUpSessionDTO) => {
        if (!cancelled) setTeamUpSession(msg);
      },
    );

    return () => {
      cancelled = true;
      removeJoinHandler?.();
      unsubscribePlayers();
      unsubscribeTeamUp();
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
        setBoardMode("floating");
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

  const dismissTeamUp = useCallback(() => setTeamUpSession(null), []);

  const isDM =
    players.find((p) => p.userId === currentUserId)?.dungeonMaster ?? false;
  const showTeamUp =
    teamUpSession !== null &&
    currentUserId !== null &&
    (isDM ||
      teamUpSession.participants.some((p) => p.userId === currentUserId));

  return (
    <CampaignSocketContext.Provider
      value={{
        players,
        currentUserId,
        subscribe,
        send,
        boardMode,
        setBoardMode,
      }}
    >
      {children}
      {boardMode === "floating" && (
        <FloatingPlayerBoard
          players={players}
          onClose={() => setBoardMode("hidden")}
          onPin={() => setBoardMode("docked")}
        />
      )}
      {showTeamUp && teamUpSession && currentUserId !== null && (
        <TeamUpModal
          key={teamUpSession.id}
          campaignId={campaignId}
          currentUserId={currentUserId}
          isDM={isDM}
          session={teamUpSession}
          onDismiss={dismissTeamUp}
        />
      )}
    </CampaignSocketContext.Provider>
  );
}
