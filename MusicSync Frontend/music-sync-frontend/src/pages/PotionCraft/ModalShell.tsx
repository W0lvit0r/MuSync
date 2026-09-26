import { ReactNode } from "react";
import { cn } from "@/lib/utils";

interface ModalShellProps {
  children: ReactNode;
  // Wider, scrollable panel for long forms (item form, item details).
  wide?: boolean;
  // Two-pane layouts (the Spells modal). `wide` is 640px, which is
  // NARROWER than Tailwind's md breakpoint (768px) -- a side-by-side
  // layout inside it would stack at every viewport width.
  xl?: boolean;
}

// Shared overlay + panel wrapper for PotionCraft's own modals (LearningModal,
// BrewingModal). Deliberately not shared with the pre-existing, unrelated
// DownloadProgressModal.tsx in the Dashboard feature — that's a different
// feature area and out of scope for this branch.
//
// When both `wide` and `xl` are set, `xl` wins.
export default function ModalShell({ children, wide = false, xl = false }: ModalShellProps) {
  return (
    <div className="fixed inset-0 z-50 flex items-center justify-center bg-black/80">
      <div
        className={cn(
          "border border-black bg-[#151515] p-6 shadow-[inset_0_1px_0_rgba(255,255,255,0.05)]",
          xl
            ? "max-h-[90vh] w-[1100px] max-w-[95vw] overflow-y-auto"
            : wide
              ? "max-h-[90vh] w-[640px] max-w-[95vw] overflow-y-auto"
              : "w-[420px]",
        )}
      >
        {children}
      </div>
    </div>
  );
}
