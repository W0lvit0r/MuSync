import { useParams } from "react-router-dom";
import { useNotesData } from "@/hooks/useNotesData";
import NotesTree from "./NotesTree";
import NotesEditor from "./NotesEditor";

export default function NotesView() {
  const { campaignId } = useParams<{ campaignId: string; isOwner: string }>();
  const notes = useNotesData(Number(campaignId));

  const isOwnPage =
    notes.selectedPage !== null &&
    notes.selectedPage.ownerId === notes.currentUserId;

  if (notes.loading) {
    return (
      <div className="flex h-screen items-center justify-center bg-[#0B0B0B]">
        <p className="text-gray-600">Loading...</p>
      </div>
    );
  }

  if (notes.error) {
    return (
      <div className="flex h-screen items-center justify-center bg-[#0B0B0B]">
        <p className="text-red-500">{notes.error}</p>
      </div>
    );
  }

  return (
    <div className="flex h-screen">
      <NotesTree
        tree={notes.tree}
        scope={notes.scope}
        onScopeChange={notes.setScope}
        selectedPageId={notes.selectedPageId}
        onSelect={notes.selectPage}
        currentUserId={notes.currentUserId}
        onCreatePage={notes.createPage}
        onMove={notes.movePage}
        onDelete={notes.deletePage}
      />
      <NotesEditor
        page={notes.selectedPage}
        isOwnPage={isOwnPage}
        onUpdate={notes.updatePage}
        onSetVisibility={notes.setVisibility}
        onUploadImage={notes.uploadImage}
      />
    </div>
  );
}
