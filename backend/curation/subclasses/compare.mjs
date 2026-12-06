// Subclass-by-subclass comparison of the two authoring passes. Features are
// compared by their mechanics signature including the class level they're
// gained at; keys, names and wording are ignored (non-SRD feature lists are
// authored independently). SRD subclasses are listed only where they
// disagree or a pass is unsure; every non-SRD subclass is listed in full
// (spec D9: the owner reviews all of them).
import { readFileSync, writeFileSync, readdirSync } from "node:fs";
import { dirname, join } from "node:path";
import { fileURLToPath } from "node:url";

const here = dirname(fileURLToPath(import.meta.url));
const readJson = (p) => JSON.parse(readFileSync(p, "utf8"));
const loadPass = (dir) => {
  const m = new Map();
  for (const f of readdirSync(join(here, dir)).filter((f) => /^batch-\d+\.json$/.test(f)).sort())
    for (const x of readJson(join(here, dir, f)).subclasses) m.set(x.sourceKey, x);
  return m;
};
const input = readJson(join(here, "input/subclasses.json"));
const A = loadPass("pass1"), B = loadPass("pass2");

const sorted = (xs, fn) => [...(xs ?? [])].map(fn).sort();
const uses = (u) => (u ? `uses ${u.source}${u.flat ? " " + u.flat : ""}${u.ability ? " " + u.ability : ""}${u.perLevelMultiplier ? " x" + u.perLevelMultiplier : ""}/${u.regainAt}${(u.rows ?? []).length ? " rows " + u.rows.map((r) => `${r.level}:${r.maxUses}`).join(",") : ""}` : "");
const dmg = (d) => `${d.amount}${d.die}${d.baseDamage ? "+" + d.baseDamage : ""} ${d.damageType}${d.valueSource && d.valueSource !== "FLAT" ? " " + d.valueSource : ""}${(d.scalingRows ?? []).length ? " scales " + d.scalingRows.map((r) => `${r.level}:${r.amount ?? ""}${r.die ?? ""}`).join(",") : ""}`;
const action = (a) => `action ${a.actionType}${a.attack ? ` attack ${a.mainAbility} r${a.range} ${a.durationAmount}${a.durationUnit}` : ""}${a.useCost > 1 ? " cost " + a.useCost : ""}${(a.damages ?? []).length ? " [" + sorted(a.damages, dmg).join("; ") + "]" : ""}`;
const effects = (ps) => sorted((ps ?? []).flatMap((p) => [
  ...(p.modifications ?? []).map((m) => `${m.targetType} ${m.adjustableValue ?? m.skill ?? m.savingThrowAbility ?? m.speedType ?? m.senseType} ${m.type} ${m.valueSource}${m.flatValue != null ? " " + m.flatValue : ""}${m.sourceAbility ? " " + m.sourceAbility : ""}`),
  ...(p.conditions ?? []).map((c) => `${c.condition} ${c.mode}`),
  ...(p.spells ?? []).map((s) => `spell ${s.spellName?.toLowerCase()} ${s.accessType}${s.maxUses ? " " + s.maxUses + "/" + s.regainAt : ""}`),
]), (x) => x);
const selection = (s) => `${s.type}${s.proficiencyCategory ? " " + s.proficiencyCategory : ""}${(s.abilities ?? []).length ? " " + [...s.abilities].sort().join("/") : ""}${s.abilityPurpose ? " " + s.abilityPurpose : ""}${s.allowRepeat ? " repeat" : ""}${s.spellLevel != null ? " lvl" + s.spellLevel : ""}${s.spellClass ? " " + s.spellClass : ""} pick ${s.picks}`;
function part(p) {
  if (p.kind === "CHOICE") {
    const opts = sorted(p.options, (o) => [uses(o.uses), ...sorted(o.actions, action), ...effects(o.passives), ...sorted(o.selections, part)].filter(Boolean).join(" + ") || "text");
    return `choose ${selection(p.selection ?? {})}${opts.length ? ` {${opts.length} options: ${summarizeOptions(opts)}}` : ""}`;
  }
  return [uses(p.uses), ...sorted(p.actions, action), ...effects(p.passives)].filter(Boolean).join(" + ") || "text";
}
// Options usually repeat one shape (six classes, five damage types): show
// each distinct shape once with a count.
function summarizeOptions(opts) {
  const counts = new Map();
  for (const o of opts) counts.set(o, (counts.get(o) ?? 0) + 1);
  return [...counts].map(([o, n]) => (n > 1 ? `${n}× (${o})` : `(${o})`)).join(", ");
}
const selectionRows = (s) => (s?.pickCounts ?? []).map((r) => `${r.level}:${r.picks}`).join(",");
const feature = (f) => `L${f.level} ${part({ ...f, selection: f.selection ? { ...f.selection, picks: selectionRows(f.selection) } : null })}`;
const signature = (s) => JSON.stringify(sorted(s.features, feature));
const byClass = {};
let md = "# Subclasses curation report: pass1 vs pass2\n\nEvery non-SRD subclass is listed (spec D9); SRD subclasses only where the passes disagree or one is unsure. **DISAGREE** = the passes' mechanics differ.\n";
let disagree = 0, unsure = 0;
for (const sin of input) {
  const a = A.get(sin.sourceKey), b = B.get(sin.sourceKey);
  if (!a || !b) { md += `\n## ${sin.name} — MISSING from ${!a ? "pass 1" : "pass 2"}\n`; disagree++; continue; }
  const differs = signature(a) !== signature(b);
  const isUnsure = [...a.features, ...b.features].some((f) => f.unsure);
  if (differs) disagree++;
  if (isUnsure) unsure++;
  if (sin.srd && !differs && !isUnsure) continue;
  if (byClass[sin.parentClass] !== true) { md += `\n# ${sin.parentClass}\n`; byClass[sin.parentClass] = true; }
  md += `\n## ${sin.name}${sin.srd ? " (SRD)" : ""}${differs ? " — **DISAGREE**" : ""}${isUnsure ? " — UNSURE" : ""}\n`;
  const render = (label, s) => {
    md += `- **${label}:**\n`;
    for (const f of s.features) md += `  - L${f.level} *${f.name}*: ${feature(f).replace(/^L\d+ /, "")}${sin.srd ? "" : ` — ${f.description}`}${f.curationNote ? ` _(note: ${f.curationNote})_` : ""}\n`;
  };
  render("A", a);
  if (differs) render("B", b);
}
writeFileSync(join(here, "report.md"), md);
console.log(JSON.stringify({ subclasses: input.length, disagree, unsure }));
