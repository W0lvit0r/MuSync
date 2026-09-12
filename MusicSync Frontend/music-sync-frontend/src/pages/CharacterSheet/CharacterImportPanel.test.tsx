import { describe, it, expect, vi } from "vitest";
import { render, screen, fireEvent } from "@testing-library/react";
import CharacterImportPanel from "./CharacterImportPanel";

function selectFile(input: HTMLElement, file: File) {
  fireEvent.change(input, { target: { files: [file] } });
}

describe("CharacterImportPanel", () => {
  it("disables the Import button until a file is chosen", () => {
    render(
      <CharacterImportPanel
        importing={false}
        importError={null}
        onImport={vi.fn()}
      />,
    );
    expect(screen.getByRole("button", { name: "Import" })).toBeDisabled();
  });

  it("rejects a non-PDF file client-side without calling onImport", () => {
    const onImport = vi.fn();
    render(
      <CharacterImportPanel
        importing={false}
        importError={null}
        onImport={onImport}
      />,
    );
    const input = document.querySelector(
      'input[type="file"]',
    ) as HTMLInputElement;
    selectFile(input, new File(["x"], "notes.txt", { type: "text/plain" }));

    expect(screen.getByText("Please choose a PDF file.")).toBeInTheDocument();
    expect(screen.getByRole("button", { name: "Import" })).toBeDisabled();
    fireEvent.click(screen.getByRole("button", { name: "Import" }));
    expect(onImport).not.toHaveBeenCalled();
  });

  it("rejects a PDF file larger than 20MB client-side without calling onImport", () => {
    const onImport = vi.fn();
    render(
      <CharacterImportPanel
        importing={false}
        importError={null}
        onImport={onImport}
      />,
    );
    const input = document.querySelector(
      'input[type="file"]',
    ) as HTMLInputElement;
    const largeFile = new File([new Uint8Array(21 * 1024 * 1024)], "large.pdf", {
      type: "application/pdf",
    });
    selectFile(input, largeFile);

    expect(screen.getByText("File is larger than 20MB.")).toBeInTheDocument();
    expect(screen.getByRole("button", { name: "Import" })).toBeDisabled();
    fireEvent.click(screen.getByRole("button", { name: "Import" }));
    expect(onImport).not.toHaveBeenCalled();
  });

  it("calls onImport with the chosen PDF file", () => {
    const onImport = vi.fn();
    render(
      <CharacterImportPanel
        importing={false}
        importError={null}
        onImport={onImport}
      />,
    );
    const input = document.querySelector(
      'input[type="file"]',
    ) as HTMLInputElement;
    const file = new File(["x"], "sheet.pdf", { type: "application/pdf" });
    selectFile(input, file);

    fireEvent.click(screen.getByRole("button", { name: "Import" }));
    expect(onImport).toHaveBeenCalledWith(file);
  });

  it("shows Importing... and disables the button while importing", () => {
    render(
      <CharacterImportPanel
        importing={true}
        importError={null}
        onImport={vi.fn()}
      />,
    );
    expect(
      screen.getByRole("button", { name: "Importing..." }),
    ).toBeDisabled();
  });

  it("shows the BE's import error message", () => {
    render(
      <CharacterImportPanel
        importing={false}
        importError="The PDF couldn't be read."
        onImport={vi.fn()}
      />,
    );
    expect(screen.getByText("The PDF couldn't be read.")).toBeInTheDocument();
  });
});
