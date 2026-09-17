import { ReactNode } from "react";
import { cn } from "@/lib/utils";

interface ModalShellProps {
  children: ReactNode;
  // Wider, scrollable panel for long forms (item form, item details).
  wide?: boolean;
}

// Shared overlay + panel wrapper for PotionCraft's own modals (LearningModal,
// BrewingModal). Deliberately not shared with the pre-existing, unrelated
// DownloadProgressModal.tsx in the Dashboard feature — that's a different
// feature area and out of scope for this branch.
export default function ModalShell({ children, wide = false }: ModalShellProps) {
  return (
    <div className="fixed inset-0 z-50 flex items-center justify-center bg-black/80">
      <div
        className={cn(
          "border border-black bg-[#151515] p-6 shadow-[inset_0_1px_0_rgba(255,255,255,0.05)]",
          wide ? "max-h-[90vh] w-[640px] max-w-[95vw] overflow-y-auto" : "w-[420px]",
        )}
      >
        {children}
      </div>
    </div>
  );
}
