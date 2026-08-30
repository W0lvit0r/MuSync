import { ReactNode } from "react";

interface ModalShellProps {
  children: ReactNode;
}

// Shared overlay + panel wrapper for PotionCraft's own modals (LearningModal,
// BrewingModal). Deliberately not shared with the pre-existing, unrelated
// DownloadProgressModal.tsx in the Dashboard feature — that's a different
// feature area and out of scope for this branch.
export default function ModalShell({ children }: ModalShellProps) {
  return (
    <div className="fixed inset-0 z-50 flex items-center justify-center bg-black/80">
      <div className="w-[420px] border border-black bg-[#151515] p-6 shadow-[inset_0_1px_0_rgba(255,255,255,0.05)]">
        {children}
      </div>
    </div>
  );
}
