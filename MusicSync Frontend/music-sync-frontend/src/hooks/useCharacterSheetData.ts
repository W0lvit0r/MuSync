import { useCallback, useEffect, useState } from "react";
import {
  getCharacters,
  importCharacter as importCharacterRequest,
  getErrorMessage,
} from "@/services/characterSheetService";
import { CharacterDTO } from "@/types/CharacterSheetTypes";
import { loadAuthData } from "@/utils/storage";

export function useCharacterSheetData(campaignId: number) {
  const [userId, setUserId] = useState<number | null>(null);
  const [character, setCharacter] = useState<CharacterDTO | null>(null);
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
        const characters = await getCharacters(campaignId, auth.id);
        if (!cancelled) setCharacter(characters[0] ?? null);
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
  }, [campaignId]);

  const importCharacter = useCallback(
    async (file: File) => {
      if (userId === null) return;
      setImporting(true);
      setImportError(null);
      try {
        const result = await importCharacterRequest(campaignId, userId, file);
        setCharacter(result);
      } catch (err) {
        console.error("Failed to import character:", err);
        setImportError(
          getErrorMessage(
            err,
            "Failed to import character. Check that the file is a D&D Beyond PDF export.",
          ),
        );
      } finally {
        setImporting(false);
      }
    },
    [campaignId, userId],
  );

  return {
    character,
    loading,
    error,
    importing,
    importError,
    importCharacter,
    // MUSYNC-257: the Conditions window writes, so it needs the caller's id.
    // The hook already resolves it from stored auth for importCharacter.
    userId,
  };
}
