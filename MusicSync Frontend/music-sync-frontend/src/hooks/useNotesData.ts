import { useCallback, useEffect, useRef, useState } from "react";
import {
  createNotePage,
  deleteNotePage,
  getErrorMessage,
  getNotesTree,
  moveNotePage,
  setNotePageVisibility,
  updateNotePage,
  uploadNotePageImage,
} from "@/services/notesService";
import {
  MoveNotePageRequestDTO,
  NotePageDTO,
  NotesScope,
  NoteVisibility,
  UpdateNotePageRequestDTO,
} from "@/types/NotesTypes";
import {
  appendRootNode,
  findNodeById,
  removeNode,
  replaceNodeFields,
} from "@/pages/Notes/notesTreeUtils";
import { loadAuthData } from "@/utils/storage";

export interface UseNotesDataResult {
  currentUserId: number | null;
  scope: NotesScope;
  setScope: (scope: NotesScope) => void;
  tree: NotePageDTO[];
  loading: boolean;
  error: string | null;
  selectedPageId: number | null;
  selectedPage: NotePageDTO | null;
  selectPage: (pageId: number | null) => void;
  createPage: () => Promise<void>;
  updatePage: (pageId: number, dto: UpdateNotePageRequestDTO) => Promise<void>;
  movePage: (pageId: number, dto: MoveNotePageRequestDTO) => Promise<void>;
  setVisibility: (pageId: number, visibility: NoteVisibility) => Promise<void>;
  deletePage: (pageId: number) => Promise<void>;
  uploadImage: (pageId: number, file: File) => Promise<string>;
}

export function useNotesData(campaignId: number): UseNotesDataResult {
  const [currentUserId, setCurrentUserId] = useState<number | null>(null);
  const [scope, setScopeState] = useState<NotesScope>("personal");
  const [tree, setTree] = useState<NotePageDTO[]>([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);
  const [selectedPageId, setSelectedPageId] = useState<number | null>(null);
  const requestIdRef = useRef(0);

  const fetchTree = useCallback(
    async (userId: number, currentScope: NotesScope) => {
      const requestId = ++requestIdRef.current;
      setLoading(true);
      setError(null);
      try {
        const result = await getNotesTree(campaignId, userId, currentScope);
        if (requestIdRef.current !== requestId) return; // superseded by a newer call
        setTree(result);
      } catch (err) {
        if (requestIdRef.current !== requestId) return;
        console.error("Failed to load notes tree:", err);
        setError(getErrorMessage(err, "Failed to load notes."));
      } finally {
        if (requestIdRef.current === requestId) setLoading(false);
      }
    },
    [campaignId],
  );

  useEffect(() => {
    let cancelled = false;

    async function init() {
      const auth = await loadAuthData();
      if (cancelled || !auth) return;
      setCurrentUserId(auth.id);
      await fetchTree(auth.id, scope);
    }

    init();

    return () => {
      cancelled = true;
    };
    // Scope changes are handled by the effect below; this one only runs
    // once auth resolves, on mount.
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [campaignId]);

  const setScope = useCallback(
    (nextScope: NotesScope) => {
      setScopeState(nextScope);
      setSelectedPageId(null);
      if (currentUserId !== null) {
        fetchTree(currentUserId, nextScope);
      }
    },
    [currentUserId, fetchTree],
  );

  const selectPage = useCallback((pageId: number | null) => {
    setSelectedPageId(pageId);
  }, []);

  const createPage = useCallback(async () => {
    if (currentUserId === null) return;
    const created = await createNotePage(campaignId, currentUserId, {
      title: "New Page",
      parentPageId: null,
    });
    setTree((prev) => appendRootNode(prev, created));
    setSelectedPageId(created.id);
  }, [campaignId, currentUserId]);

  const updatePage = useCallback(
    async (pageId: number, dto: UpdateNotePageRequestDTO) => {
      if (currentUserId === null) return;
      try {
        const updated = await updateNotePage(
          campaignId,
          currentUserId,
          pageId,
          dto,
        );
        setTree((prev) =>
          replaceNodeFields(prev, pageId, {
            title: updated.title,
            content: updated.content,
          }),
        );
      } catch (err) {
        throw new Error(getErrorMessage(err, "Failed to save page."));
      }
    },
    [campaignId, currentUserId],
  );

  const movePage = useCallback(
    async (pageId: number, dto: MoveNotePageRequestDTO) => {
      if (currentUserId === null) return;
      try {
        await moveNotePage(campaignId, currentUserId, pageId, dto);
        await fetchTree(currentUserId, scope);
      } catch (err) {
        throw new Error(getErrorMessage(err, "Failed to move page."));
      }
    },
    [campaignId, currentUserId, scope, fetchTree],
  );

  const setVisibility = useCallback(
    async (pageId: number, visibility: NoteVisibility) => {
      if (currentUserId === null) return;
      try {
        const updated = await setNotePageVisibility(
          campaignId,
          currentUserId,
          pageId,
          { visibility },
        );
        setTree((prev) =>
          replaceNodeFields(prev, pageId, { visibility: updated.visibility }),
        );
      } catch (err) {
        throw new Error(getErrorMessage(err, "Failed to change visibility."));
      }
    },
    [campaignId, currentUserId],
  );

  const deletePage = useCallback(
    async (pageId: number) => {
      if (currentUserId === null) return;
      try {
        await deleteNotePage(campaignId, currentUserId, pageId);
        setTree((prev) => removeNode(prev, pageId));
      } catch (err) {
        throw new Error(getErrorMessage(err, "Failed to delete page."));
      }
    },
    [campaignId, currentUserId],
  );

  const uploadImage = useCallback(
    async (pageId: number, file: File) => {
      if (currentUserId === null) throw new Error("Not signed in.");
      try {
        const { url } = await uploadNotePageImage(campaignId, currentUserId, pageId, file);
        return url;
      } catch (err) {
        throw new Error(getErrorMessage(err, "Failed to upload image."));
      }
    },
    [campaignId, currentUserId],
  );

  const selectedPage =
    selectedPageId === null ? null : findNodeById(tree, selectedPageId);

  return {
    currentUserId,
    scope,
    setScope,
    tree,
    loading,
    error,
    selectedPageId,
    selectedPage,
    selectPage,
    createPage,
    updatePage,
    movePage,
    setVisibility,
    deletePage,
    uploadImage,
  };
}
