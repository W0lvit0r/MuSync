import { useEffect, useState } from "react";
import { MusicTrackDTO } from "@/pages/MuSync/Dashboard/MusicTypes";
import arrowLeftIcon from "@/assets/left-arrow.png";
import arrowRightIcon from "@/assets/right-arrow.png";
import crossIcon from "@/assets/cross.png";
import { SearchBar } from "../Components/SearchBar";

interface EditMusicPlaylistProps {
  open: boolean;
  songs: MusicTrackDTO[];
  playlistNameInitial: string;
  chosenInitital: MusicTrackDTO[];
  onSubmit: (name: string, chosenSongs: number[]) => void;
  onClose: () => void;
}

export default function EditMusicPlaylistDialog({
  open,
  songs,
  chosenInitital,
  playlistNameInitial,
  onClose,
  onSubmit,
}: EditMusicPlaylistProps) {
  const [available, setAvailable] = useState<MusicTrackDTO[]>(songs);
  const [chosen, setChosen] = useState<MusicTrackDTO[]>([]);
  const [playlistName, setPlaylistName] = useState("");

  const [allSongsSearch, setAllSongsSearch] = useState("");
  const [allSongsSourceFilter, setAllSongsSourceFilter] = useState<
    "LOCAL" | "REMOTE" | "BOTH"
  >("BOTH");
  const [allSongsSearchBy, setAllSongsSearchBy] = useState<"ARTIST" | "NAME">(
    "NAME",
  );

  const [chosenSongsSearch, setChosenSongsSearch] = useState("");
  const [chosenSongsSourceFilter, setChosenSongsSourceFilter] = useState<
    "LOCAL" | "REMOTE" | "BOTH"
  >("BOTH");
  const [chosenSongsSearchBy, setChosenSongsSearchBy] = useState<
    "ARTIST" | "NAME"
  >("NAME");

  useEffect(() => {
    if (open) {
      setAvailable(songs);
      setChosen(chosenInitital);
      setPlaylistName(playlistNameInitial);
    }
  }, [songs, open]);

  if (!open) return null;

  const addSong = (song: MusicTrackDTO) => {
    setAvailable((prev) => prev.filter((s) => s.id !== song.id));
    setChosen((prev) => [...prev, song]);
  };

  const removeSong = (song: MusicTrackDTO) => {
    setChosen((prev) => prev.filter((s) => s.id !== song.id));
    setAvailable((prev) => [...prev, song]);
  };

  const handleSubmit = () => {
    if (!playlistName.trim()) return;
    const songIds = chosen.map((song) => song.id);
    onSubmit(playlistName, songIds);
  };

  const filteredAllSongs = available.filter((track) => {
    if (
      track.sourceType != allSongsSourceFilter &&
      allSongsSourceFilter != "BOTH"
    ) {
      return false;
    }
    if (allSongsSearchBy == "ARTIST") {
      return track.artist
        ?.toLowerCase()
        .includes(allSongsSearch.toLocaleLowerCase());
    }
    if (allSongsSearchBy == "NAME") {
      return track.title
        ?.toLowerCase()
        .includes(allSongsSearch.toLocaleLowerCase());
    }
  });

  const filteredChosenSongs = chosen.filter((track) => {
    if (
      track.sourceType != chosenSongsSourceFilter &&
      chosenSongsSourceFilter != "BOTH"
    ) {
      return false;
    }
    if (chosenSongsSearchBy == "ARTIST") {
      return track.artist
        ?.toLowerCase()
        .includes(chosenSongsSearch.toLocaleLowerCase());
    }
    if (chosenSongsSearchBy == "NAME") {
      return track.title
        ?.toLowerCase()
        .includes(chosenSongsSearch.toLocaleLowerCase());
    }
  });

  return (
    <div className="fixed inset-0 z-50 flex items-center justify-center bg-black/70">
      <div className="flex h-[60vh] w-[1200px] flex-col border border-black bg-[#151515] shadow-[inset_0_1px_0_rgba(255,255,255,0.05)]">
        {/* Header */}
        <div className="flex items-center justify-between border-b border-black bg-[#1E1E1E] px-6 py-3 text-[#EDEDED] shadow-[inset_0_-2px_0_rgba(0,0,0,0.7)]">
          <h2 className="text-xl tracking-wide">
            Edit Playlist {playlistNameInitial}
          </h2>
          <button
            onClick={onClose}
            className="border border-black bg-[#111111] px-4 py-1 shadow-[inset_0_-2px_0_rgba(0,0,0,0.6)] hover:bg-[#1E1E1E]"
          >
            <img
              src={crossIcon}
              alt="Back"
              className="pointer-events-none h-7 w-7 brightness-125 contrast-125 drop-shadow-[0_0_1px_rgba(255,255,255,0.8)] invert"
            />
          </button>
        </div>

        {/* Dual List */}
        <div className="flex h-3/4 flex-1 gap-4 overflow-hidden p-4">
          {/* Available */}
          <div className="h-full flex-1 overflow-y-auto border border-black bg-[#0B0B0B] p-3">
            <div className="grid grid-rows-2 items-center border-b text-center tracking-wide text-[#EDEDED]">
              <h3 className="text-lg">All Songs</h3>
              <SearchBar
                search={allSongsSearch}
                setSearch={setAllSongsSearch}
                source={allSongsSourceFilter}
                setSource={setAllSongsSourceFilter}
                searchBy={allSongsSearchBy}
                setSearchBy={setAllSongsSearchBy}
                placeholder="Search all songs..."
              />
            </div>
            {filteredAllSongs.map((song) => (
              <div
                key={song.id}
                className="mb-2 flex items-center border border-black bg-[#111111] px-3 py-2 text-center"
              >
                <div className="grid-rows grid grow">
                  <span className="text-lg">{song.title}</span>
                  <span className="text-m text-gray-500">{song.artist}</span>
                </div>
                <button
                  onClick={() => addSong(song)}
                  className="border border-black bg-[#151515] px-2 py-1 hover:bg-[#1E1E1E]"
                >
                  <img
                    src={arrowRightIcon}
                    alt="Inspect"
                    className="pointer-events-none h-7 w-7 brightness-125 contrast-125 drop-shadow-[0_0_1px_rgba(255,255,255,0.8)] invert"
                  />
                </button>
              </div>
            ))}
          </div>

          {/* Chosen */}
          <div className="h-full flex-1 overflow-y-auto border border-black bg-[#0B0B0B] p-3">
            <div className="grid grid-rows-2 items-center border-b text-center tracking-wide text-[#EDEDED]">
              <h3 className="text-lg">Chosen Songs</h3>
              <SearchBar
                search={chosenSongsSearch}
                setSearch={setChosenSongsSearch}
                source={chosenSongsSourceFilter}
                setSource={setChosenSongsSourceFilter}
                searchBy={chosenSongsSearchBy}
                setSearchBy={setChosenSongsSearchBy}
                placeholder="Search chosen songs..."
              />
            </div>
            {filteredChosenSongs.map((song) => (
              <div
                key={song.id}
                className="mb-2 flex items-center border border-black bg-[#111111] px-3 py-2 text-center"
              >
                <button
                  onClick={() => removeSong(song)}
                  className="border border-black bg-[#151515] px-2 py-1 hover:bg-[#1E1E1E]"
                >
                  <img
                    src={arrowLeftIcon}
                    alt="Inspect"
                    className="pointer-events-none h-7 w-7 brightness-125 contrast-125 drop-shadow-[0_0_1px_rgba(255,255,255,0.8)] invert"
                  />
                </button>
                <div className="grid-rows grid grow">
                  <span className="text-lg">{song.title}</span>
                  <span className="text-m text-gray-500">{song.artist}</span>
                </div>
              </div>
            ))}
          </div>
        </div>

        {/* Footer */}
        <div className="flex items-center gap-4 border-t border-black p-4">
          <input
            className="flex-1 border border-black bg-[#0B0B0B] px-3 py-2 text-[#EDEDED]"
            placeholder="Playlist name..."
            value={playlistName}
            onChange={(e) => setPlaylistName(e.target.value)}
          />

          <button
            onClick={handleSubmit}
            className="border border-black bg-[#111111] px-6 py-2 text-white shadow-[inset_0_-2px_0_rgba(0,0,0,0.6)] hover:bg-[#1E1E1E]"
          >
            SAVE
          </button>
        </div>
      </div>
    </div>
  );
}
