// Time entry across Scheduling uses hour/minute dropdowns rather than a
// native <input type="time">, restricted to 15-minute steps — nobody
// needs to cut a session off at 22:11. The BE contract stores "HH:mm:ss".

export const HOUR_OPTIONS: string[] = Array.from({ length: 24 }, (_, h) =>
  String(h).padStart(2, "0"),
);

export const MINUTE_OPTIONS: string[] = ["00", "15", "30", "45"];

// "Open End" is a plain FE convention, not a BE concept: a session that
// runs until whenever is just encoded as the literal end time 23:59 —
// the BE has no null/open-ended end time. Displayed and offered as
// "Open End" wherever an end time is shown or picked.
export const OPEN_END_TIME = "23:59:00";

export function isOpenEndTime(time: string | null): boolean {
  return time === OPEN_END_TIME;
}

// Floors an arbitrary minute (e.g. from a value saved before this
// restriction existed) down to the nearest allowed option, so display
// never shows a value outside MINUTE_OPTIONS. Deliberately floors rather
// than rounds to nearest — rounding up can carry into the next hour,
// which would silently change an existing saved time.
function floorToMinuteOption(minute: number): string {
  const stepped = Math.floor(minute / 15) * 15;
  return String(stepped).padStart(2, "0");
}

export interface HourMinute {
  hour: string; // "" or "00".."23"
  minute: string; // "" or one of MINUTE_OPTIONS
}

export function parseTime(time: string | null): HourMinute {
  if (!time) return { hour: "", minute: "" };
  const hour = time.slice(0, 2);
  const minute = floorToMinuteOption(Number(time.slice(3, 5)));
  return { hour, minute };
}

export function formatTime(hour: string, minute: string): string | null {
  if (!hour || !minute) return null;
  return `${hour}:${minute}:00`;
}
