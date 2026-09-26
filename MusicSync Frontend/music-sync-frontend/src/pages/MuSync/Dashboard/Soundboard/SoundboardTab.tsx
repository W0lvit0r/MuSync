import { useState } from "react";
import { SoundboardGroupDTO } from "@/types/MusicTypes";
import { Button } from "@/components/ui/button";

interface SoundboardTabProps {
    isActive: boolean;
    groupDTO: SoundboardGroupDTO;
    onActivate: (id: number) => void;
    onRename: (newName: string) => void;
}


export function SoundboardTab({ isActive, groupDTO, onActivate, onRename }: SoundboardTabProps) {

    // Editing group name
    const [isEditingName, setIsEditingName] = useState(false);
    const [groupNameDraft, setGroupNameDraft] = useState("");

    return (
        <div
            className={`
        flex items-center justify-center gap-2
        px-6 py-2 grow
        border-r border-black
        ${isActive
                    ? "bg-[#2F2F2F] text-lg text-white shadow-[inset_0_-2px_0_rgba(0,0,0,0.6)]"
                    : "bg-[#111111] text-[#EDEDED] cursor-pointer"
                }
    `}
            onClick={() => onActivate(groupDTO.id)}
        >
            {isActive && isEditingName ? (
                <input
                    className="bg-gray-800 border border-gray-600 rounded px-2 py-1 text-sm text-white w-32"
                    value={groupNameDraft}
                    autoFocus
                    onChange={e => setGroupNameDraft(e.target.value)}
                    onBlur={() => {
                        onRename(groupNameDraft);
                        setIsEditingName(false);
                    }}
                    onKeyDown={(e) => {
                        if (e.key === "Enter") {
                            onRename(groupNameDraft);
                            setIsEditingName(false);
                        }
                    }}
                />
            ) : (
                <>
                    <span className="whitespace-nowrap">{groupDTO.name}</span>
                    {isActive && (
                        <Button
                            variant="ghost"
                            size="icon"
                            className="h-6 w-6 p-0 text-white/70 hover:text-white"
                            onClick={(e) => {
                                e.stopPropagation(); // prevent tab switch
                                setIsEditingName(true);
                                setGroupNameDraft(groupDTO.name);
                            }}
                        >
                            ✏️
                        </Button>
                    )}
                </>
            )}
        </div>
    );

}