import { Navigate, useNavigate, useParams } from "react-router-dom";
import { useClassesData } from "@/hooks/useClassesData";
import { useClassEntries } from "@/hooks/useClassEntries";
import { useSubclassesData } from "@/hooks/useSubclassesData";
import { ClassDTO, isGlobalClass } from "@/types/ClassesTypes";
import ClassList from "./ClassList";
import ClassDetail from "./ClassDetail";

export default function DmSpaceClassesView() {
  const { campaignId, isOwner } = useParams<{
    campaignId: string;
    isOwner: string;
  }>();
  const navigate = useNavigate();
  const {
    classes,
    loading,
    error,
    selectedClassId,
    selectedClass,
    selectClass,
    createClass,
    renameClass,
    updateClass,
    updateBudgets,
    deleteClass,
    createFeature,
    updateFeature,
    deleteFeature,
    createOption,
    createAction,
    updateAction,
    deleteAction,
    skillDefinitions,
    spells,
    referenceError,
    createPassive,
    updatePassive,
    deletePassive,
    createEffect,
    updateEffect,
    deleteEffect,
    setReplaces,
    copyClass,
  } = useClassesData(Number(campaignId));
  const classEntries = useClassEntries(Number(campaignId));
  // Not the hook's reference data (skills/spells) -- that duplication of the
  // fetch already made by useClassesData is acceptable for this DM-only view.
  const { groups: subclassGroups } = useSubclassesData(Number(campaignId));

  async function handleCopy(classId: number): Promise<ClassDTO> {
    const copy = await copyClass(classId);
    selectClass(copy.id);
    return copy;
  }

  if (isOwner !== "1") {
    return <Navigate to={`/homepage/${campaignId}/${isOwner}`} replace />;
  }

  return (
    <div className="flex min-h-screen flex-col bg-[#0B0B0B] text-[#EDEDED]">
      <div className="flex items-center justify-between border-b border-[#1E1E1E] px-8 py-5">
        <div>
          <h1 className="text-2xl tracking-wide">Classes</h1>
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
      ) : error && classes.length === 0 ? (
        <div className="flex flex-1 items-center justify-center">
          <p className="text-red-500">{error}</p>
        </div>
      ) : (
        <div className="flex flex-1">
          <ClassList
            classes={classes}
            selectedClassId={selectedClassId}
            onSelect={selectClass}
            onCreate={createClass}
            onRename={renameClass}
            onDelete={deleteClass}
          />
          <div className="flex-1">
            {selectedClass ? (
              <ClassDetail
                cls={selectedClass}
                onUpdateClass={updateClass}
                onUpdateBudgets={updateBudgets}
                onCreateFeature={createFeature}
                onUpdateFeature={updateFeature}
                onDeleteFeature={deleteFeature}
                onCreateAction={createAction}
                onUpdateAction={updateAction}
                onDeleteAction={deleteAction}
                skillDefinitions={skillDefinitions}
                spells={spells}
                referenceError={referenceError}
                onCreatePassive={createPassive}
                onUpdatePassive={updatePassive}
                onDeletePassive={deletePassive}
                onCreateEffect={createEffect}
                onUpdateEffect={updateEffect}
                onDeleteEffect={deleteEffect}
                globals={classes.filter(isGlobalClass)}
                onSetReplaces={setReplaces}
                onCopy={handleCopy}
                allClasses={classes}
                classEntries={classEntries.entries}
                classEntriesError={classEntries.error}
                onAssignClassEntry={classEntries.assign}
                onCreateOption={createOption}
                onOpenSubclasses={(classId) =>
                  navigate(`/dm-space/${campaignId}/${isOwner}/subclasses?classId=${classId}`)
                }
                subclassGroups={subclassGroups}
                onAssignSubclass={classEntries.assignSubclass}
              />
            ) : (
              <p className="px-8 py-6 text-sm text-gray-500">
                Select a class, or create one.
              </p>
            )}
          </div>
        </div>
      )}
    </div>
  );
}
