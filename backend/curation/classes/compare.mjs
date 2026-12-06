// Feature-by-feature comparison of the two class authoring passes (E6).
// SRD features are compared by key: mechanics signature only, wording
// ignored; only disagreeing or unsure ones are listed. The Artificer's
// feature lists are authored independently, so it is compared as a whole
// (signatures including level) and always listed in full (spec D9).
import { readFileSync, writeFileSync, readdirSync } from "node:fs";
import { dirname, join } from "node:path";
import { fileURLToPath } from "node:url";

const here = dirname(fileURLToPath(import.meta.url));
const readJson = (p) => JSON.parse(readFileSync(p, "utf8"));
const loadPass = (dir) => {
  const m = new Map();
  for (const f of readdirSync(join(here, dir)).filter((f) => /^batch-\d+\.json$/.test(f)).sort())
    for (const x of readJson(join(here, dir, f)).classes) m.set(x.classKey, x);
  return m;
};
const input = readJson(join(here, "input/classes.json"));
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
let md = "# Class features curation report: pass1 vs pass2\n\nSRD features are listed only where the passes disagree or one is unsure; the Artificer is listed in full (spec D9). **DISAGREE** = the passes' mechanics differ.\n";
let disagree = 0, unsure = 0;
const line = (f, withText) => `L${f.level} *${f.name}*: ${feature(f).replace(/^L\d+ /, "")}${withText ? ` — ${f.description}` : ""}${f.curationNote ? ` _(note: ${f.curationNote})_` : ""}`;
const options = (f) => (f.options ?? []).map((o) => `    - ${o.name}: ${o.description}\n`).join("");
for (const cin of input) {
  const a = A.get(cin.classKey), b = B.get(cin.classKey);
  md += `\n# ${cin.classKey}${cin.srd ? "" : " (non-SRD: review all)"}\n`;
  if (!a || !b) { md += `\nMISSING from ${!a ? "pass 1" : "pass 2"}\n`; disagree++; continue; }
  if (!cin.srd) {
    const differs = signature(a) !== signature(b);
    if (differs) disagree++;
    for (const [label, s] of [["A", a], ["B", b]]) {
      md += `\n## Pass ${label}${differs ? " — **DISAGREE**" : ""}\n`;
      for (const f of s.features) md += `- ${line(f, true)}${f.unsure ? " — UNSURE" : ""}\n${options(f)}`;
      if (!differs) break;
    }
    continue;
  }
  for (const fin of cin.features) {
    const fa = a.features.find((f) => f.sourceKey === fin.sourceKey), fb = b.features.find((f) => f.sourceKey === fin.sourceKey);
    const differs = feature(fa) !== feature(fb);
    const isUnsure = fa.unsure || fb.unsure;
    if (differs) disagree++;
    if (isUnsure) unsure++;
    if (!differs && !isUnsure) continue;
    md += `\n## ${fin.name} (${fin.sourceKey})${differs ? " — **DISAGREE**" : ""}${isUnsure ? " — UNSURE" : ""}\n- **A:** ${line(fa)}\n`;
    if (differs) md += `- **B:** ${line(fb)}\n`;
  }
}
writeFileSync(join(here, "report.md"), md);
console.log(JSON.stringify({ classes: input.length, disagree, unsure }));
