import { useEffect } from "react";
import { useSpellLists } from "@/hooks/useSpellLists";
import { useSpellSearch } from "@/hooks/useSpellSearch";
import {
  DISCARD_CHANGES_MESSAGE,
  SpellListDraftChanges,
  useSpellListDraft,
} from "@/hooks/useSpellListDraft";
import SpellListDetail from "./SpellListDetail";
import SpellListList from "./SpellListList";

export interface SpellListsTabProps {
  campaignId: number;
  onDirtyChange: (dirty: boolean) => void;
}

export default function SpellListsTab({ campaignId, onDirtyChange }: SpellListsTabProps) {
  const lists = useSpellLists(campaignId);
  const search = useSpellSearch(campaignId);
  const draft = useSpellListDraft(lists.selectedList);

  useEffect(() => {
    onDirtyChange(draft.isDirty);
  }, [draft.isDirty, onDirtyChange]);

  function confirmDiscard(): boolean {
    return !draft.isDirty || window.confirm(DISCARD_CHANGES_MESSAGE);
  }

  function handleSelect(listId: number) {
    if (listId === lists.selectedListId) return;
    // A save in flight may still fail; let it settle on the current list
    // before allowing a switch, so its error doesn't land on the next one.
    if (draft.saving) return;
    if (confirmDiscard()) lists.selectList(listId);
  }

  async function handleCreate(name: string) {
    if (draft.saving) {
      throw new Error("Wait for the save to finish.");
    }
    // Creating selects the new list, which would drop the current draft.
    if (!confirmDiscard()) {
      throw new Error("Save or discard your changes first.");
    }
    await lists.createList(name);
  }

  async function handleSaveContents(changes: SpellListDraftChanges) {
    if (!lists.selectedList) return;
    await lists.saveListContents(lists.selectedList.id, changes.classes, changes.spellIds);
  }

  if (lists.loading) {
    return (
      <div className="flex flex-1 items-center justify-center">
        <p className="text-gray-600">Loading...</p>
      </div>
    );
  }

  if (lists.error && lists.lists.length === 0) {
    return (
      <div className="flex flex-1 items-center justify-center">
        <p className="text-red-500">{lists.error}</p>
      </div>
    );
  }

  return (
    <div className="flex flex-1">
      <SpellListList
        lists={lists.lists}
        selectedListId={lists.selectedListId}
        onSelect={handleSelect}
        onCreate={handleCreate}
        onRename={lists.renameList}
        onDelete={lists.deleteList}
      />
      <div className="flex-1">
        {lists.selectedList ? (
          <SpellListDetail
            list={lists.selectedList}
            homebrewClasses={lists.homebrewClasses}
            draft={draft}
            search={search}
            onSaveContents={handleSaveContents}
          />
        ) : (
          <p className="px-8 py-6 text-sm text-gray-500">Select or create a spell list.</p>
        )}
      </div>
    </div>
  );
}
