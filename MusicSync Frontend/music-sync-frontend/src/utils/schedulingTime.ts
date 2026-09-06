// The BE contract uses "HH:mm:ss" (e.g. "19:30:00"); <input type="time">
// works in "HH:mm". These convert between the two at the form boundary.

export function toTimeInputValue(time: string | null): string {
  if (!time) return "";
  return time.slice(0, 5);
}

export function fromTimeInputValue(value: string): string | null {
  if (!value) return null;
  return `${value}:00`;
}
