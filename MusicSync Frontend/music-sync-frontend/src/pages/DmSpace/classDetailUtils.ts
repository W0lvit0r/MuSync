import { CasterProgression, UpdateClassRequestDTO } from "@/types/ClassesTypes";

// A class loaded with casterProgression: null means no DM has ever set it --
// distinct from NONE, which means a DM decided the class does not cast. The
// backend leaves the stored value unchanged when casterProgression is
// omitted from the PUT body, so an untouched dropdown (still just showing
// its "NONE" display default) must never send that key, or a null would
// silently harden into an explicit NONE.
export function buildUpdateClassPayload(
  name: string,
  progression: CasterProgression | null,
  touched: boolean,
): UpdateClassRequestDTO {
  return touched ? { name, casterProgression: progression } : { name };
}
