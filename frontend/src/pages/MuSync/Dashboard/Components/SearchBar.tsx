interface SearchBarProps {
  search: string;
  setSearch: (v: string) => void;
  source: "LOCAL" | "REMOTE" | "BOTH";
  setSource: (v: "LOCAL" | "REMOTE" | "BOTH") => void;
  searchBy: "ARTIST" | "NAME";
  setSearchBy: (v: "ARTIST" | "NAME") => void;
  placeholder: string;
}

export function SearchBar({
  search,
  setSearch,
  source,
  setSource,
  searchBy,
  setSearchBy,
  placeholder,
}: SearchBarProps) {
  return (
    <div className="flex gap-2">
      <select
        value={source}
        onChange={(e) => setSource(e.target.value as any)}
        className="rounded-md border border-black bg-[#0F0F0F] text-[#EDEDED]"
      >
        <option value="BOTH">Both</option>
        <option value="LOCAL">Local</option>
        <option value="REMOTE">Remote</option>
      </select>

      <input
        type="text"
        value={search}
        onChange={(e) => setSearch(e.target.value)}
        placeholder={placeholder}
        className="grow border border-black bg-[#111111] text-[#EDEDED]"
      />

      <button
        type="button"
        onClick={() => setSearchBy(searchBy === "NAME" ? "ARTIST" : "NAME")}
        className="relative h-9 w-28 rounded-full border border-black bg-[#0F0F0F]"
      >
        <span
          className={`absolute left-1 top-1 h-7 w-12 rounded-full bg-[#1E1E1E] transition-transform ${
            searchBy === "ARTIST" ? "translate-x-14" : ""
          }`}
        />
        <span className="absolute left-3 top-1/2 -translate-y-1/2 text-xs text-gray-400">
          NAME
        </span>
        <span className="absolute right-3 top-1/2 -translate-y-1/2 text-xs text-gray-400">
          ARTIST
        </span>
      </button>
    </div>
  );
}
