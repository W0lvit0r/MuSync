interface CloseButtonProps {
  onClick: () => void;
}

// The lone right-aligned "Close" button shared by BrewingModal's four
// terminal phases (start-failed, aborted, success, failed).
export default function CloseButton({ onClick }: CloseButtonProps) {
  return (
    <div className="mt-4 flex justify-end">
      <button
        onClick={onClick}
        className="border border-[#2A2A2A] bg-[#111111] px-4 py-2 text-sm tracking-wide text-gray-400 transition hover:bg-[#1A1A1A]"
      >
        Close
      </button>
    </div>
  );
}
