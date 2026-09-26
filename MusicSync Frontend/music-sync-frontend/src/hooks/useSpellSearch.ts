import { useCallback, useEffect, useRef, useState } from "react";
import {
  createSpell as createSpellRequest,
  searchSpells,
  updateSpell as updateSpellRequest,
} from "@/services/spellsService";
import { getErrorMessage } from "@/services/classesService";
import {
  EMPTY_SPELL_FILTERS,
  PageDTO,
  SpellDTO,
  SpellRequestDTO,
  SpellSearchFilters,
} from "@/types/SpellsTypes";
import { loadAuthData } from "@/utils/storage";

export const NAME_DEBOUNCE_MS = 300;

export interface UseSpellSearchResult {
  filters: SpellSearchFilters;
  page: number;
  result: PageDTO<SpellDTO> | null;
  loading: boolean;
  error: string | null;
  setFilters: (partial: Partial<SpellSearchFilters>) => void;
  setPage: (page: number) => void;
  refresh: () => void;
  createSpell: (dto: SpellRequestDTO) => Promise<SpellDTO>;
  updateSpell: (spellId: number, dto: SpellRequestDTO) => Promise<SpellDTO>;
}

export function useSpellSearch(campaignId: number): UseSpellSearchResult {
  const [userId, setUserId] = useState<number | null>(null);
  const [filters, setFiltersState] = useState<SpellSearchFilters>(EMPTY_SPELL_FILTERS);
  const [debouncedName, setDebouncedName] = useState(EMPTY_SPELL_FILTERS.name);
  const [page, setPageState] = useState(0);
  const [refreshCount, setRefreshCount] = useState(0);
  const [result, setResult] = useState<PageDTO<SpellDTO> | null>(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);
  // Only the newest request may write state, so a slow response for an old
  // filter can't overwrite the results of a newer one.
  const latestRequest = useRef(0);

  useEffect(() => {
    let cancelled = false;
    loadAuthData().then((auth) => {
      if (cancelled) return;
      if (auth) setUserId(auth.id);
      else setLoading(false);
    });
    return () => {
      cancelled = true;
    };
  }, []);

  useEffect(() => {
    if (filters.name === debouncedName) return;
    const handle = setTimeout(() => {
      setDebouncedName(filters.name);
      setPageState(0);
    }, NAME_DEBOUNCE_MS);
    return () => clearTimeout(handle);
  }, [filters.name, debouncedName]);

  useEffect(() => {
    if (userId === null) return;
    const requestId = ++latestRequest.current;
    setLoading(true);
    setError(null);
    searchSpells(
      campaignId,
      userId,
      { name: debouncedName, level: filters.level, school: filters.school },
      page,
    )
      .then((data) => {
        if (requestId === latestRequest.current) setResult(data);
      })
      .catch((err) => {
        if (requestId !== latestRequest.current) return;
        console.error("Failed to search spells:", err);
        setError(getErrorMessage(err, "Failed to load spells."));
      })
      .finally(() => {
        if (requestId === latestRequest.current) setLoading(false);
      });
  }, [campaignId, userId, debouncedName, filters.level, filters.school, page, refreshCount]);

  const setFilters = useCallback((partial: Partial<SpellSearchFilters>) => {
    setFiltersState((prev) => ({ ...prev, ...partial }));
    // Name changes reset the page when the debounce fires instead, so
    // typing doesn't trigger an extra fetch with the old name.
    if ("level" in partial || "school" in partial) {
      setPageState(0);
    }
  }, []);

  const setPage = useCallback((next: number) => {
    setPageState(next);
  }, []);

  const refresh = useCallback(() => {
    setRefreshCount((count) => count + 1);
  }, []);

  const createSpell = useCallback(
    async (dto: SpellRequestDTO) => {
      if (userId === null) throw new Error("Not logged in.");
      try {
        const saved = await createSpellRequest(campaignId, userId, dto);
        refresh();
        return saved;
      } catch (err) {
        throw new Error(getErrorMessage(err, "Failed to create spell."));
      }
    },
    [campaignId, userId, refresh],
  );

  const updateSpell = useCallback(
    async (spellId: number, dto: SpellRequestDTO) => {
      if (userId === null) throw new Error("Not logged in.");
      try {
        const saved = await updateSpellRequest(campaignId, userId, spellId, dto);
        refresh();
        return saved;
      } catch (err) {
        throw new Error(getErrorMessage(err, "Failed to update spell."));
      }
    },
    [campaignId, userId, refresh],
  );

  return {
    filters,
    page,
    result,
    loading,
    error,
    setFilters,
    setPage,
    refresh,
    createSpell,
    updateSpell,
  };
}
