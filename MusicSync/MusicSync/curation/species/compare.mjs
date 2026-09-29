// Feature-by-feature comparison of the two species passes. Compares the
// MECHANICS only: kind, uses, selection, options, actions, damages and
// scaling, passive effects. Free text (names, descriptions, labels, notes) is
// ignored for agreement. A feature is FLAGGED when:
//   - the passes' mechanics disagree, or
//   - either pass marked it unsure, or
//   - it is a non-SRD feature (seeding spec D9: always owner-reviewed).
// Species-level spellcastingAbilities are compared too. Open5e has no
// structured species mechanics, so there is no third opinion here.
//
// Usage: node compare.mjs   -> writes report.md, prints a JSON summary
import { readFileSync, writeFileSync, readdirSync } from "node:fs";
import { dirname, join } from "node:path";
import { fileURLToPath } from "node:url";

const here = dirname(fileURLToPath(import.meta.url));
const readJson = (p) => JSON.parse(readFileSync(p, "utf8"));
const loadPass = (dir) => {
  const m = new Map();
  for (const f of readdirSync(join(here, dir)).filter((f) => /^batch-\d+\.json$/.test(f)).sort())
    for (const s of readJson(join(here, dir, f)).species) m.set(s.sourceKey, s);
  return m;
};
const input = readJson(join(here, "input/species.json")).filter((s) => s.role === "leaf");
const A = loadPass("pass1"), B = loadPass("pass2");

const sortBy = (xs, key) => [...(xs ?? [])].map(key).sort();
const uses = (u) => (u ? `${u.source}|${u.flat ?? ""}|${u.ability ?? ""}|${u.perLevelMultiplier ?? ""}|${u.regainAt}|${(u.rows ?? []).map((r) => `${r.level}:${r.maxUses}`).join(",")}` : "-");
const damage = (d) => `${d.die}|${d.amount}|${d.baseDamage ?? ""}|${d.damageType}|${d.valueSource ?? "FLAT"}|${d.abilityRef ?? ""}|${d.castQuantity ?? 1}|${(d.scalingRows ?? []).map((r) => `${r.level}:${r.amount ?? ""}/${r.die ?? ""}/${r.flatDamage ?? ""}`).join(",")}`;
const action = (a) => `${a.actionType}|${a.attack}|${a.mainAbility ?? ""}|${a.range ?? ""}|${a.durationAmount ?? ""}${a.durationUnit ?? ""}|${a.useCost ?? 1}|[${sortBy(a.damages, damage)}]`;
const mod = (m) => `${m.targetType}|${m.adjustableValue ?? m.skill ?? m.savingThrowAbility ?? m.speedType ?? m.senseType}|${m.type}|${m.valueSource}|${m.flatValue ?? ""}|${m.sourceAbility ?? ""}`;
const passiveEffects = (ps) => sortBy((ps ?? []).flatMap((p) => [
  ...(p.modifications ?? []).map((m) => "mod:" + mod(m)),
  ...(p.conditions ?? []).map((c) => `cond:${c.condition}|${c.mode}`),
  ...(p.spells ?? []).map((s) => `spell:${s.spellName?.toLowerCase()}|${s.accessType}|${s.maxUses ?? ""}|${s.regainAt ?? ""}`),
]), (x) => x);
const selection = (s) => (s ? `${s.type}|${s.proficiencyCategory ?? ""}|${sortBy(s.abilities, (x) => x)}|${s.abilityPurpose ?? ""}|${!!s.allowRepeat}|${s.spellLevel ?? ""}|${(s.pickCounts ?? []).map((r) => `${r.level}:${r.picks}`).join(",")}` : "-");
const option = (o) => `${o.sourceKey}|${uses(o.uses)}|[${sortBy(o.actions, action)}]|[${passiveEffects(o.passives)}]`;
const mechanics = (f) => f ? JSON.stringify({
  kind: f.kind, uses: uses(f.uses), selection: selection(f.selection),
  options: sortBy(f.options, option), actions: sortBy(f.actions, action), effects: passiveEffects(f.passives),
}) : "missing";

// Human-readable one-liner of a feature's mechanics for the report.
function summary(f) {
  if (!f) return "_missing_";
  const parts = [f.kind];
  if (f.uses) parts.push(`uses ${uses(f.uses)}`);
  if (f.selection) parts.push(`choose ${selection(f.selection)}`);
  if (f.options?.length) parts.push(`${f.options.length} options: ${f.options.map((o) => `${o.name}[${(o.actions ?? []).map((a) => (a.damages ?? []).map((d) => `${d.amount}${d.die} ${d.damageType}${(d.scalingRows ?? []).length ? " scales " + d.scalingRows.map((r) => r.level + ":" + (r.amount ?? "")).join("/") : ""}`).join("+")).join(";")}]`).join(", ")}`);
  for (const a of f.actions ?? []) parts.push(`action ${a.name}: ${action(a)}`);
  const eff = passiveEffects(f.passives);
  if (eff.length) parts.push(`effects ${eff.join("; ")}`);
  return parts.join(" · ");
}

const flagged = [];
let total = 0;
for (const leaf of input) {
  const a = A.get(leaf.sourceKey), b = B.get(leaf.sourceKey);
  if (!a || !b) { flagged.push({ leaf: leaf.name, key: leaf.sourceKey, reasons: [`missing from ${!a ? "pass 1" : "pass 2"}`] }); continue; }
  const sa = JSON.stringify([...(a.spellcastingAbilities ?? [])].sort()), sb = JSON.stringify([...(b.spellcastingAbilities ?? [])].sort());
  if (sa !== sb) flagged.push({ leaf: leaf.name, key: leaf.sourceKey, field: "spellcastingAbilities", reasons: ["passes disagree"], a: sa, b: sb });
  for (const fin of leaf.features) {
    total++;
    const fa = a.features.find((f) => f.sourceKey === fin.sourceKey), fb = b.features.find((f) => f.sourceKey === fin.sourceKey);
    const reasons = [];
    if (mechanics(fa) !== mechanics(fb)) reasons.push("passes disagree");
    if (fa?.unsure || fb?.unsure) reasons.push("marked unsure");
    if (!fin.srd) reasons.push("non-SRD (always reviewed)");
    if (reasons.length) flagged.push({ leaf: leaf.name, key: fin.sourceKey, name: fin.name, srd: fin.srd, text: fin.text, reasons, fa, fb });
  }
}

let md = `# Species curation report: pass1 vs pass2\n\n${flagged.length} flagged of ${total} features (plus species-level fields).\n`;
let lastLeaf = null;
for (const x of flagged) {
  if (x.leaf !== lastLeaf) { md += `\n## ${x.leaf}\n`; lastLeaf = x.leaf; }
  if (x.field) { md += `- **${x.field}**: ${x.reasons.join("; ")} — A ${x.a}, B ${x.b}\n`; continue; }
  md += `\n### ${x.name} (\`${x.key}\`) — ${x.reasons.join("; ")}\n`;
  if (x.srd && x.text) md += `> ${x.text.replace(/\n/g, "\n> ")}\n\n`;
  md += `- **A:** ${summary(x.fa)}\n`;
  if (!x.srd) md += `  - A text: ${x.fa?.description ?? "_none_"}\n`;
  if (x.fa?.curationNote) md += `  - A note: ${x.fa.curationNote}\n`;
  md += `- **B:** ${summary(x.fb)}\n`;
  if (!x.srd) md += `  - B text: ${x.fb?.description ?? "_none_"}\n`;
  if (x.fb?.curationNote) md += `  - B note: ${x.fb.curationNote}\n`;
}
writeFileSync(join(here, "report.md"), md);
const count = (r) => flagged.filter((x) => x.reasons.some((y) => y.startsWith(r))).length;
console.log(JSON.stringify({ features: total, flagged: flagged.length, disagree: count("passes disagree"), unsure: count("marked unsure"), nonSrd: count("non-SRD") }));
