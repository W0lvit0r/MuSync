import { useState } from "react";
import { ChevronDown, ChevronRight, Pencil, Trash2 } from "lucide-react";
import {
  ClassDTO,
  FeatureDTO,
  FeatureRequestDTO,
} from "@/types/ClassesTypes";
import FeatureFormModal from "./FeatureFormModal";

export interface ClassDetailProps {
  cls: ClassDTO;
  onCreateFeature: (classId: number, dto: FeatureRequestDTO) => Promise<void>;
  onUpdateFeature: (
    classId: number,
    featureId: number,
    dto: FeatureRequestDTO,
  ) => Promise<void>;
  onDeleteFeature: (classId: number, featureId: number) => Promise<void>;
}

export default function ClassDetail({
  cls,
  onCreateFeature,
  onUpdateFeature,
  onDeleteFeature,
}: ClassDetailProps) {
  const [expandedIds, setExpandedIds] = useState<Set<number>>(new Set());
  const [showCreateModal, setShowCreateModal] = useState(false);
  const [editingFeature, setEditingFeature] = useState<FeatureDTO | null>(null);

  function toggleExpand(id: number) {
    setExpandedIds((prev) => {
      const next = new Set(prev);
      if (next.has(id)) next.delete(id);
      else next.add(id);
      return next;
    });
  }

  return (
    <div className="flex-1 px-8 py-6">
      <div className="mb-4 flex items-center justify-between">
        <h2 className="text-xl tracking-wide">{cls.name}</h2>
        <button
          onClick={() => setShowCreateModal(true)}
          className="border border-[#2A2A2A] bg-[#151515] px-4 py-2 text-sm tracking-wide text-[#EDEDED] transition hover:bg-[#1E1E1E]"
        >
          + Add Feature
        </button>
      </div>

      <div className="flex flex-col gap-2">
        {cls.features.map((feature) => {
          const isExpanded = expandedIds.has(feature.id);
          return (
            <div key={feature.id} className="border border-[#1E1E1E]">
              <div
                onClick={() => toggleExpand(feature.id)}
                className="group flex cursor-pointer items-center gap-2 px-4 py-3 hover:bg-[#141414]"
              >
                {isExpanded ? (
                  <ChevronDown className="size-4 shrink-0" />
                ) : (
                  <ChevronRight className="size-4 shrink-0" />
                )}
                <span className="flex-1 text-sm">
                  {`Level ${feature.level} — ${feature.description}`}
                </span>
                {feature.maxUses != null && (
                  <span className="text-xs text-gray-500">
                    {`${feature.maxUses}× / ${feature.regainAt}`}
                  </span>
                )}
                <button
                  aria-label={`Edit feature ${feature.description}`}
                  onClick={(e) => {
                    e.stopPropagation();
                    setEditingFeature(feature);
                  }}
                  className="hidden shrink-0 group-hover:block"
                >
                  <Pencil className="size-3 text-gray-400 hover:text-[#EDEDED]" />
                </button>
                <button
                  aria-label={`Delete feature ${feature.description}`}
                  onClick={(e) => {
                    e.stopPropagation();
                    if (
                      window.confirm(
                        `Delete "${feature.description}" and every Action/Damage under it?`,
                      )
                    ) {
                      onDeleteFeature(cls.id, feature.id);
                    }
                  }}
                  className="hidden shrink-0 group-hover:block"
                >
                  <Trash2 className="size-3 text-gray-400 hover:text-red-400" />
                </button>
              </div>

              {isExpanded && (
                <div className="border-t border-[#1E1E1E] px-4 py-2">
                  {feature.actions.length === 0 ? (
                    <p className="py-1 text-xs text-gray-600">No actions yet.</p>
                  ) : (
                    feature.actions
                      .filter((a) => a.parentActionId === null)
                      .map((topAction) => (
                        <div key={topAction.id}>
                          <p className="flex items-center gap-2 py-1 text-sm text-gray-300">
                            <span>{`${topAction.actionType} — ${topAction.description}`}</span>
                            {topAction.isAttack && (
                              <span className="text-xs text-red-400">ATK</span>
                            )}
                          </p>
                          {feature.actions
                            .filter((a) => a.parentActionId === topAction.id)
                            .map((sub) => (
                              <p
                                key={sub.id}
                                className="flex items-center gap-2 py-1 pl-6 text-sm text-gray-400"
                              >
                                <span>{`${sub.actionType} — ${sub.description}`}</span>
                                {sub.isAttack && (
                                  <span className="text-xs text-red-400">ATK</span>
                                )}
                              </p>
                            ))}
                        </div>
                      ))
                  )}
                </div>
              )}
            </div>
          );
        })}
      </div>

      {showCreateModal && (
        <FeatureFormModal
          onClose={() => setShowCreateModal(false)}
          onSubmit={(dto) => onCreateFeature(cls.id, dto)}
        />
      )}

      {editingFeature && (
        <FeatureFormModal
          initial={editingFeature}
          onClose={() => setEditingFeature(null)}
          onSubmit={(dto) => onUpdateFeature(cls.id, editingFeature.id, dto)}
        />
      )}
    </div>
  );
}
