import { useEffect, useState } from "react";
import { MusicTrackDTO } from "@/types/MusicTypes";
import crossIcon from "@/assets/cross.png";
import { SearchBar } from "../Components/SearchBar";

interface SongRequestModalProps {
  open: boolean;
  songs: MusicTrackDTO[];
  onSend: (musicTrackId: number) => Promise<void>;
  onClose: () => void;
}

export default function SongRequestModal({
  open,
  songs,
  onSend,
  onClose,
}: SongRequestModalProps) {
  const [selected, setSelected] = useState<MusicTrackDTO | null>(null);
  const [search, setSearch] = useState("");
  const [sourceFilter, setSourceFilter] = useState<
    "LOCAL" | "REMOTE" | "BOTH"
  >("BOTH");
  const [searchBy, setSearchBy] = useState<"ARTIST" | "NAME">("NAME");
  const [sending, setSending] = useState(false);
  const [error, setError] = useState<string | null>(null);

  useEffect(() => {
    if (open) {
      setSelected(null);
      setSearch("");
      setError(null);
    }
  }, [open]);

  if (!open) return null;

  const filteredSongs = songs.filter((track) => {
    if (track.sourceType !== sourceFilter && sourceFilter !== "BOTH") {
      return false;
    }
    if (searchBy === "ARTIST") {
      return track.artist?.toLowerCase().includes(search.toLowerCase());
    }
    return track.title?.toLowerCase().includes(search.toLowerCase());
  });

  async function handleSend() {
    if (!selected) return;
    setSending(true);
    setError(null);
    try {
      await onSend(selected.id);
      onClose();
    } catch (err) {
      console.error("Failed to send song request:", err);
      setError("Failed to send song request.");
    } finally {
      setSending(false);
    }
  }

  return (
    <div className="fixed inset-0 z-50 flex items-center justify-center bg-black/70">
      <div className="flex h-[60vh] w-[700px] flex-col border border-black bg-[#151515] shadow-[inset_0_1px_0_rgba(255,255,255,0.05)]">
        {/* Header */}
        <div className="flex items-center justify-between border-b border-black bg-[#1E1E1E] px-6 py-3 text-[#EDEDED] shadow-[inset_0_-2px_0_rgba(0,0,0,0.7)]">
          <h2 className="text-xl tracking-wide">Send Song Request</h2>
          <button
            onClick={onClose}
            className="flex items-center gap-2 border border-black bg-[#111111] px-4 py-1 text-sm shadow-[inset_0_-2px_0_rgba(0,0,0,0.6)] hover:bg-[#1E1E1E]"
          >
            <img
              src={crossIcon}
              alt="Back"
              className="pointer-events-none h-5 w-5 brightness-125 contrast-125 drop-shadow-[0_0_1px_rgba(255,255,255,0.8)] invert"
            />
            Back
          </button>
        </div>

        {/* Song list */}
        <div className="flex flex-1 flex-col gap-3 overflow-hidden p-4">
          <SearchBar
            search={search}
            setSearch={setSearch}
            source={sourceFilter}
            setSource={setSourceFilter}
            searchBy={searchBy}
            setSearchBy={setSearchBy}
            placeholder="Search songs..."
          />
          <div className="flex-1 overflow-y-auto border border-black bg-[#0B0B0B] p-3">
            {filteredSongs.map((song) => (
              <button
                key={song.id}
                onClick={() => setSelected(song)}
                className={`mb-2 flex w-full items-center border px-3 py-2 text-left transition ${
                  selected?.id === song.id
                    ? "border-[#3A3A3A] bg-[#1E1E1E]"
                    : "border-black bg-[#111111] hover:bg-[#161616]"
                }`}
              >
                <div className="grid grow grid-rows-2">
                  <span className="text-lg text-[#EDEDED]">{song.title}</span>
                  <span className="text-m text-gray-500">{song.artist}</span>
                </div>
              </button>
            ))}
          </div>
        </div>

        {error && <p className="px-4 text-sm text-red-400">{error}</p>}

        {/* Footer */}
        <div className="flex items-center justify-end gap-4 border-t border-black p-4">
          <button
            onClick={handleSend}
            disabled={!selected || sending}
            className="border border-black bg-[#111111] px-6 py-2 text-white shadow-[inset_0_-2px_0_rgba(0,0,0,0.6)] hover:bg-[#1E1E1E] disabled:cursor-not-allowed disabled:opacity-40"
          >
            {sending ? "Sending..." : "Send Song Request"}
          </button>
        </div>
      </div>
    </div>
  );
}
