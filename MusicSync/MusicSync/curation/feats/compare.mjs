// Feat-by-feat comparison of the two authoring passes. The passes author
// the part structure themselves, so parts are compared as a multiset of
// mechanics signatures: keys, names and wording are ignored. Compared:
// repeatable, prerequisites, and every part's kind, uses, selection
// (type, category, abilities, purpose, repeat, spell level/class, picks),
// options (recursively, with their nested Selections), actions, damages and
// passive effects.
//
// Every feat is reported (spec D9: all non-SRD feats go to the owner), with
// a DISAGREE marker where the mechanics differ and UNSURE where a pass said
// so. Output: report.md plus a JSON summary.
import { readFileSync, writeFileSync, readdirSync } from "node:fs";
import { dirname, join } from "node:path";
import { fileURLToPath } from "node:url";

const here = dirname(fileURLToPath(import.meta.url));
const readJson = (p) => JSON.parse(readFileSync(p, "utf8"));
const loadPass = (dir) => {
  const m = new Map();
  for (const f of readdirSync(join(here, dir)).filter((f) => /^batch-\d+\.json$/.test(f)).sort())
    for (const x of readJson(join(here, dir, f)).feats) m.set(x.sourceKey, x);
  return m;
};
const input = readJson(join(here, "input/feats.json"));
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
const prereq = (p) => `${p.type}${p.value != null ? " " + p.value : ""}${(p.abilities ?? []).length ? " " + [...p.abilities].sort().join("/") : ""}${p.proficiencyValue ? " " + p.proficiencyValue : ""}${p.requiredFeat ? " " + p.requiredFeat : ""}${p.type === "TEXT" ? " (text)" : ""}`;
const signature = (f) => JSON.stringify({ repeatable: f.repeatable, prereqs: sorted(f.prerequisites, prereq), parts: sorted(f.parts, part) });

let md = "# Feats curation report: pass1 vs pass2\n\nEvery feat is listed (spec D9). **DISAGREE** = the passes' mechanics differ; **UNSURE** = a pass flagged it.\n";
let disagree = 0, unsure = 0;
for (const fin of input) {
  const a = A.get(fin.sourceKey), b = B.get(fin.sourceKey);
  if (!a || !b) { md += `\n## ${fin.name} — MISSING from ${!a ? "pass 1" : "pass 2"}\n`; disagree++; continue; }
  const differs = signature(a) !== signature(b);
  const isUnsure = a.unsure || b.unsure;
  if (differs) disagree++;
  if (isUnsure) unsure++;
  md += `\n## ${fin.name}${fin.srd ? " (SRD)" : ""}${differs ? " — **DISAGREE**" : ""}${isUnsure ? " — UNSURE" : ""}\n`;
  const render = (label, f) => {
    md += `- **${label}:** ${f.repeatable ? "repeatable · " : ""}${(f.prerequisites ?? []).length ? "requires " + f.prerequisites.map(prereq).join(", ") + " · " : ""}${f.description}\n`;
    for (const p of f.parts ?? []) md += `  - *${p.name}*: ${part(p)} — ${p.description}${p.curationNote ? ` _(note: ${p.curationNote})_` : ""}\n`;
    if (f.curationNote) md += `  - feat note: ${f.curationNote}\n`;
  };
  render("A", a);
  if (differs) render("B", b);
}
writeFileSync(join(here, "report.md"), md);
console.log(JSON.stringify({ feats: input.length, disagree, unsure }));
