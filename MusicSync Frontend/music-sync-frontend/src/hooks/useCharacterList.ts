import { useCallback, useEffect, useState } from "react";
import {
  getCharacters,
  importCharacter as importCharacterRequest,
  getErrorMessage,
} from "@/services/characterSheetService";
import { CharacterDTO } from "@/types/CharacterSheetTypes";
import { loadAuthData } from "@/utils/storage";

export function useCharacterList(campaignId: number) {
  const [userId, setUserId] = useState<number | null>(null);
  const [characters, setCharacters] = useState<CharacterDTO[]>([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);
  const [importing, setImporting] = useState(false);
  const [importError, setImportError] = useState<string | null>(null);

  useEffect(() => {
    if (Number.isNaN(campaignId)) {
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
        const result = await getCharacters(campaignId, auth.id);
        if (!cancelled) setCharacters(result);
      } catch (err) {
        console.error("Failed to load characters:", err);
        if (!cancelled) setError("Failed to load characters.");
      } finally {
        if (!cancelled) setLoading(false);
      }
    }

    init();

    return () => {
      cancelled = true;
    };
  }, [campaignId]);

  const importCharacter = useCallback(
    async (file: File): Promise<CharacterDTO | null> => {
      if (userId === null) return null;
      setImporting(true);
      setImportError(null);
      try {
        const result = await importCharacterRequest(campaignId, userId, file);
        setCharacters((prev) => [...prev, result]);
        return result;
      } catch (err) {
        console.error("Failed to import character:", err);
        setImportError(
          getErrorMessage(
            err,
            "Failed to import character. Check that the file is a D&D Beyond PDF export.",
          ),
        );
        return null;
      } finally {
        setImporting(false);
      }
    },
    [campaignId, userId],
  );

  return {
    characters,
    loading,
    error,
    userId,
    importing,
    importError,
    importCharacter,
  };
}
