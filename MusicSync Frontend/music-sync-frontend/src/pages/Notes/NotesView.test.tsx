import { describe, it, expect, vi } from "vitest";
import { render, screen } from "@testing-library/react";
import { MemoryRouter, Route, Routes } from "react-router-dom";
import NotesView from "./NotesView";
import * as useNotesDataModule from "@/hooks/useNotesData";

vi.mock("@/hooks/useNotesData");

function renderAt(path: string) {
  return render(
    <MemoryRouter initialEntries={[path]}>
      <Routes>
        <Route path="/notes/:campaignId/:isOwner" element={<NotesView />} />
      </Routes>
    </MemoryRouter>,
  );
}

describe("NotesView", () => {
  it("passes the campaign's tree to NotesTree and the selected page to NotesEditor", () => {
    vi.mocked(useNotesDataModule.useNotesData).mockReturnValue({
      currentUserId: 5,
      scope: "personal",
      setScope: vi.fn(),
      tree: [
        {
          id: 1,
          ownerId: 5,
          title: "Sessions",
          content: "",
          parentPageId: null,
          position: 0,
          visibility: "PRIVATE",
          children: [],
        },
      ],
      loading: false,
      error: null,
      selectedPageId: null,
      selectedPage: null,
      selectPage: vi.fn(),
      createPage: vi.fn(),
      updatePage: vi.fn(),
      movePage: vi.fn(),
      setVisibility: vi.fn(),
      deletePage: vi.fn(),
      uploadImage: vi.fn(),
    });

    renderAt("/notes/7/1");

    expect(useNotesDataModule.useNotesData).toHaveBeenCalledWith(7);
    expect(screen.getByText("Sessions")).toBeInTheDocument();
    expect(screen.getByText(/select a page/i)).toBeInTheDocument();
  });
});
