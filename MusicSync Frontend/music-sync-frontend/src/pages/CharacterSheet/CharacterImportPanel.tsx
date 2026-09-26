import { useRef, useState } from "react";

const MAX_PDF_BYTES = 20 * 1024 * 1024;

interface CharacterImportPanelProps {
  importing: boolean;
  importError: string | null;
  onImport: (file: File) => void;
}

export default function CharacterImportPanel({
  importing,
  importError,
  onImport,
}: CharacterImportPanelProps) {
  const fileInputRef = useRef<HTMLInputElement>(null);
  const [selectedFile, setSelectedFile] = useState<File | null>(null);
  const [clientError, setClientError] = useState<string | null>(null);

  function handleFileChange(e: React.ChangeEvent<HTMLInputElement>) {
    const file = e.target.files?.[0];
    if (!file) return;
    if (file.type !== "application/pdf") {
      setClientError("Please choose a PDF file.");
      setSelectedFile(null);
      return;
    }
    if (file.size > MAX_PDF_BYTES) {
      setClientError("File is larger than 20MB.");
      setSelectedFile(null);
      return;
    }
    setClientError(null);
    setSelectedFile(file);
  }

  function handleImport() {
    if (selectedFile) onImport(selectedFile);
  }

  return (
    <div className="flex flex-1 flex-col items-center justify-center gap-4 text-center">
      <p className="text-gray-400">
        Import a D&D Beyond PDF export to create your character.
      </p>
      <input
        ref={fileInputRef}
        type="file"
        accept="application/pdf"
        hidden
        onChange={handleFileChange}
      />
      <div className="flex items-center gap-4">
        <button
          onClick={() => fileInputRef.current?.click()}
          className="border border-[#2A2A2A] bg-[#111111] px-4 py-2 text-sm tracking-wide text-gray-400 transition hover:bg-[#1A1A1A]"
        >
          Choose File
        </button>
        <span className="text-sm text-gray-500">
          {selectedFile ? selectedFile.name : "No file chosen"}
        </span>
      </div>
      {(clientError || importError) && (
        <p className="text-sm text-red-500">{clientError ?? importError}</p>
      )}
      <button
        onClick={handleImport}
        disabled={!selectedFile || importing}
        className="border border-[#2A2A2A] bg-[#151515] px-6 py-2 text-sm tracking-wide text-[#EDEDED] transition hover:bg-[#1E1E1E] disabled:cursor-not-allowed disabled:opacity-40"
      >
        {importing ? "Importing..." : "Import"}
      </button>
    </div>
  );
}
