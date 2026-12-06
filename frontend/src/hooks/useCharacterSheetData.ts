import { useEffect, useState } from "react";
import { getCharacters } from "@/services/characterSheetService";
import { CharacterDTO } from "@/types/CharacterSheetTypes";
import { loadAuthData } from "@/utils/storage";

export function useCharacterSheetData(campaignId: number, characterId: number) {
  const [userId, setUserId] = useState<number | null>(null);
  const [character, setCharacter] = useState<CharacterDTO | null>(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);

  useEffect(() => {
    if (Number.isNaN(campaignId) || Number.isNaN(characterId)) {
      setError("Invalid campaign.");
      setLoading(false);
      return;
    }

    let cancelled = false;

    async function init() {
      const auth = await loadAuthData();
      if (cancelled) return;
      if (!auth) {
        setError("Not logged in.");
        setLoading(false);
        return;
      }
      setUserId(auth.id);
      try {
        const characters = await getCharacters(campaignId, auth.id);
        if (cancelled) return;
        const found = characters.find((c) => c.id === characterId) ?? null;
        setCharacter(found);
        setError(found ? null : "Character not found.");
      } catch (err) {
        console.error("Failed to load characters:", err);
        if (!cancelled) setError("Failed to load character.");
      } finally {
        if (!cancelled) setLoading(false);
      }
    }

    init();

    return () => {
      cancelled = true;
    };
  }, [campaignId, characterId]);

  return {
    character,
    loading,
    error,
    // MUSYNC-257: the Conditions window writes, so it needs the caller's id.
    userId,
  };
}
