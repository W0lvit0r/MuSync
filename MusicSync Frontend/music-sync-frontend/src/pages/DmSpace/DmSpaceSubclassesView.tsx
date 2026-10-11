import { useEffect, useState } from "react";
import { Navigate, useNavigate, useParams, useSearchParams } from "react-router-dom";
import { useSubclassesData } from "@/hooks/useSubclassesData";
import { CasterProgression, isReadOnlySubclass } from "@/types/ClassesTypes";
import SubclassList, { SubclassSelection } from "./SubclassList";
import SubclassDetail from "./SubclassDetail";
import CreateSubclassModal from "./CreateSubclassModal";

export default function DmSpaceSubclassesView() {
  const { campaignId, isOwner } = useParams<{
    campaignId: string;
    isOwner: string;
  }>();
  const navigate = useNavigate();
  const [searchParams, setSearchParams] = useSearchParams();
  const {
    groups,
    loading,
    error,
    createSubclass,
    renameSubclass,
    deleteSubclass,
    treeApiFor,
    skillDefinitions,
    spells,
    spellClasses,
    referenceError,
    setCasterProgression,
    clearCasterProgression,
    setSpellcastingAbility,
    setSpellListClass,
    subclassBudgets,
    subclassBudgetsError,
    loadSubclassBudgets,
    setSubclassBudgets,
  } = useSubclassesData(Number(campaignId));
  // Group and subclass together: the same subclass can be listed in two
  // groups with different `inherited` flags.
  const [selection, setSelection] = useState<SubclassSelection | null>(null);
  const [showCreateModal, setShowCreateModal] = useState(false);

  if (isOwner !== "1") {
    return <Navigate to={`/homepage/${campaignId}/${isOwner}`} replace />;
  }

  const classIdParam = searchParams.get("classId");
  const filterClassId = classIdParam !== null && classIdParam !== "" ? Number(classIdParam) : null;
  const visibleGroups =
    filterClassId === null ? groups : groups.filter((g) => g.classId === filterClassId);

  const selectedGroup = selection
    ? groups.find((g) => g.classId === selection.groupClassId) ?? null
    : null;
  const selectedSubclass = selectedGroup
    ? selectedGroup.subclasses.find((s) => s.id === selection!.subclassId) ?? null
    : null;

  // getSubclassGroups never carries a subclass's real budget rows (only the
  // single-subclass GET and the budgets PUT response do -- see
  // useSubclassesData), so the real rows are fetched on demand whenever the
  // selection lands on a subclass that can actually edit them.
  useEffect(() => {
    if (selectedSubclass && !isReadOnlySubclass(selectedSubclass)) {
      loadSubclassBudgets(selectedSubclass.id);
    }
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [selectedSubclass?.id]);

  async function handleCreate(
    classId: number,
    name: string,
    casterProgression: CasterProgression | null,
  ) {
    const created = await createSubclass(classId, name, casterProgression);
    setSelection({ groupClassId: classId, subclassId: created.id });
  }

  async function handleDelete(subclassId: number) {
    await deleteSubclass(subclassId);
    setSelection(null);
  }

  return (
    <div className="flex min-h-screen flex-col bg-[#0B0B0B] text-[#EDEDED]">
      <div className="flex items-center justify-between border-b border-[#1E1E1E] px-8 py-5">
        <div>
          <h1 className="text-2xl tracking-wide">Subclasses</h1>
          <p className="mt-0.5 text-sm text-gray-500">
            Campaign #{campaignId} &middot; DM-Space
          </p>
        </div>
        <button
          onClick={() => navigate(`/dm-space/${campaignId}/${isOwner}`)}
          className="border border-[#2A2A2A] bg-[#111111] px-4 py-2 text-sm tracking-wide text-gray-400 transition hover:bg-[#1A1A1A]"
        >
          Back
        </button>
      </div>

      {loading ? (
        <div className="flex flex-1 items-center justify-center">
          <p className="text-gray-600">Loading...</p>
        </div>
      ) : error && groups.length === 0 ? (
        <div className="flex flex-1 items-center justify-center">
          <p className="text-red-500">{error}</p>
        </div>
      ) : (
        <div className="flex flex-1">
          <SubclassList
            groups={visibleGroups}
            selected={selection}
            onSelect={(groupClassId, subclassId) => setSelection({ groupClassId, subclassId })}
            onCreate={() => setShowCreateModal(true)}
            onShowAll={filterClassId === null ? undefined : () => setSearchParams({})}
          />
          <div className="flex-1">
            {error && <p className="px-8 pt-4 text-xs text-red-500">{error}</p>}
            {selectedGroup && selectedSubclass ? (
              <SubclassDetail
                key={`${selectedGroup.classId}-${selectedSubclass.id}`}
                subclass={selectedSubclass}
                selectionLevel={selectedGroup.selectionLevel}
                onRename={(name) => renameSubclass(selectedSubclass.id, name)}
                onDelete={() => handleDelete(selectedSubclass.id)}
                api={treeApiFor(selectedSubclass.id)}
                skillDefinitions={skillDefinitions}
                spells={spells}
                spellClasses={spellClasses}
                referenceError={referenceError}
                onSetCasterProgression={(cp) => setCasterProgression(selectedSubclass.id, cp)}
                onClearCasterProgression={() => clearCasterProgression(selectedSubclass.id)}
                onSetSpellcastingAbility={(a) => setSpellcastingAbility(selectedSubclass.id, a)}
                onSetSpellListClass={(classId) => setSpellListClass(selectedSubclass.id, classId)}
                budgets={subclassBudgets[selectedSubclass.id] ?? []}
                budgetsLoaded={selectedSubclass.id in subclassBudgets}
                budgetsError={subclassBudgetsError[selectedSubclass.id] ?? null}
                onRetryLoadBudgets={() => loadSubclassBudgets(selectedSubclass.id)}
                onSaveBudgets={(rows) => setSubclassBudgets(selectedSubclass.id, rows)}
              />
            ) : (
              <p className="px-8 py-6 text-sm text-gray-500">
                Select a subclass, or create one.
              </p>
            )}
          </div>
        </div>
      )}

      {showCreateModal && (
        <CreateSubclassModal
          groups={groups}
          initialClassId={filterClassId}
          onClose={() => setShowCreateModal(false)}
          onSubmit={handleCreate}
        />
      )}
    </div>
  );
}
