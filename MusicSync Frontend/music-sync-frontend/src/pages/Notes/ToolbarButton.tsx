import { LucideIcon } from "lucide-react";
import { Button } from "@/components/ui/button";
import { cn } from "@/lib/utils";

export const activeToolbarButtonClasses = "bg-[#333333] text-[#EDEDED]";

export interface ToolbarButtonProps {
  ariaLabel: string;
  icon: LucideIcon;
  isActive?: boolean;
  disabled?: boolean;
  onClick: () => void;
}

export default function ToolbarButton({
  ariaLabel,
  icon: Icon,
  isActive,
  disabled,
  onClick,
}: ToolbarButtonProps) {
  return (
    <Button
      variant="ghost"
      size="sm"
      aria-label={ariaLabel}
      aria-pressed={isActive}
      disabled={disabled}
      onMouseDown={(e) => e.preventDefault()}
      onClick={onClick}
      className={cn(isActive && activeToolbarButtonClasses)}
    >
      <Icon className="size-4" />
    </Button>
  );
}
