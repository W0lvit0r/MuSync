package org.wolvitor.Classes.startup;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.core.io.ClassPathResource;
import org.wolvitor.CharacterSheet.entities.SkillDefinition;
import org.wolvitor.CharacterSheet.repos.ClassSpellBudgetRepository;
import org.wolvitor.CharacterSheet.repos.SkillDefinitionRepository;
import org.wolvitor.CharacterSheet.startup.SkillDefinitionSeeder;
import org.wolvitor.Classes.entities.Feature;
import org.wolvitor.Classes.repos.CharacterClassRepository;
import org.wolvitor.Classes.repos.FeatRepository;
import org.wolvitor.Classes.repos.SpeciesRepository;
import org.wolvitor.Classes.repos.SubclassRepository;
import org.wolvitor.Classes.services.FeatureDtoMapper;
import org.wolvitor.Spells.repos.SpellRepository;
import org.wolvitor.Spells.startup.SrdSpellSeedApplier;
import org.wolvitor.common.repos.SeedStateRepository;
import org.wolvitor.dtos.Classes.ActionDTO;
import org.wolvitor.dtos.Classes.ConditionEffectDTO;
import org.wolvitor.dtos.Classes.DamageDTO;
import org.wolvitor.dtos.Classes.EffectDTO;
import org.wolvitor.dtos.Classes.FeatureDTO;
import org.wolvitor.dtos.Classes.ModificationEffectDTO;
import org.wolvitor.dtos.Classes.PassiveDTO;
import org.wolvitor.dtos.Classes.ProficiencyEffectDTO;
import org.wolvitor.dtos.Classes.SpellEffectDTO;
import org.wolvitor.migrations.PostgresMigrationTestBase;

import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;
import java.util.stream.StreamSupport;

import static org.assertj.core.api.Assertions.assertThat;

// Seeding spec, "Round trip": every feature of the four feature-tree seed
// files (class features, subclasses, species, feats) is applied through the
// REAL appliers, read back through FeatureDtoMapper.toDto -- the mapper every
// class, subclass, species and feat GET endpoint uses for its feature tree --
// and compared field by field with the seed JSON: scalars, uses and use rows,
// Selection fields and pick counts, options and nested Selections, actions
// with their damages, and passives with their effects (skills and spells
// resolved back to their names). Proves the write side and the read side
// agree on the whole shipped content, not just a sample.
//
// Shares the plain PostgresMigrationTestBase context (no @Import): builds its
// appliers with `new`, inside @DataJpaTest's per-method transaction.
class SeededContentRoundTripTest extends PostgresMigrationTestBase {

    private static final ObjectMapper MAPPER = new ObjectMapper();

    @Autowired
    private CharacterClassRepository classRepository;
    @Autowired
    private SubclassRepository subclassRepository;
    @Autowired
    private SpeciesRepository speciesRepository;
    @Autowired
    private FeatRepository featRepository;
    @Autowired
    private ClassSpellBudgetRepository budgetRepository;
    @Autowired
    private SpellRepository spellRepository;
    @Autowired
    private SkillDefinitionRepository skillDefinitionRepository;
    @Autowired
    private SeedStateRepository seedStateRepository;
    @Autowired
    private EntityManager entityManager;

    private Map<Long, String> spellNames;
    private Map<Long, String> skillNames;
    private Map<String, Long> classIds;

    private static JsonNode read(String path) {
        try (InputStream in = new ClassPathResource(path).getInputStream()) {
            return MAPPER.readTree(in);
        } catch (IOException e) {
            throw new RuntimeException(e);
        }
    }

    // Production order (umbrella spec D15), every applier on its real file.
    private void seedEverything() {
        SeedFeatureWriter writer = new SeedFeatureWriter(skillDefinitionRepository, spellRepository);
        new SkillDefinitionSeeder(skillDefinitionRepository).onStartup();
        new GlobalClassSeeder(classRepository).onStartup();
        new SubclassSelectionSeeder(classRepository).onStartup();
        new SrdSpellSeedApplier(spellRepository, classRepository, seedStateRepository).apply();
        new SrdClassFeatureSeedApplier(classRepository, writer, seedStateRepository).apply();
        new SrdSubclassSeedApplier(subclassRepository, classRepository, budgetRepository, writer, seedStateRepository).apply();
        new SrdSpeciesSeedApplier(speciesRepository, classRepository, writer, seedStateRepository).apply();
        new SrdFeatSeedApplier(featRepository, classRepository, writer, seedStateRepository).apply();
        entityManager.flush();
        // See the seeder tests' flushAndClear: fresh rows need planner stats.
        entityManager.createNativeQuery("ANALYZE").executeUpdate();
        entityManager.clear();

        spellNames = spellRepository.findAll().stream()
                .collect(Collectors.toMap(s -> s.getId(), s -> s.getName().toLowerCase()));
        skillNames = skillDefinitionRepository.findAll().stream()
                .collect(Collectors.toMap(SkillDefinition::getId, SkillDefinition::getName));
        classIds = classRepository.findAll().stream().filter(c -> c.getSourceKey() != null && c.getCampaignId() == null)
                .collect(Collectors.toMap(c -> c.getSourceKey(), c -> c.getId()));
    }

    private Feature featureBySourceKey(String key) {
        List<Feature> found = entityManager.createQuery("select f from Feature f where f.sourceKey = :k", Feature.class)
                .setParameter("k", key).getResultList();
        assertThat(found).as("seeded feature %s", key).hasSize(1);
        return found.get(0);
    }

    @Test
    void everySeededFeatureReadsBackAsItsSeedEntry() {
        seedEverything();
        int checked = 0;
        // file, the entries' feature-list field, and whether features carry levels (feats D5: no).
        for (String[] spec : List.of(
                new String[]{"seed/srd-class-features.json", "features", "levels"},
                new String[]{"seed/srd-subclasses.json", "features", "levels"},
                new String[]{"seed/srd-species.json", "features", "levels"},
                new String[]{"seed/srd-feats.json", "parts", "none"})) {
            boolean levels = spec[2].equals("levels");
            for (JsonNode entry : read(spec[0]).get("entries")) {
                for (JsonNode seed : entry.get(spec[1])) {
                    FeatureDTO dto = FeatureDtoMapper.toDto(featureBySourceKey(seed.get("sourceKey").asText()));
                    compareFeature(seed.get("sourceKey").asText(), seed, dto, levels ? seed.get("level").asInt() : 1);
                    checked++;
                }
            }
        }
        // 181 class features + 44 subclasses' + 112 species + 97 feat parts, roughly.
        assertThat(checked).isGreaterThan(500);
    }

    // A class/subclass/species feature, a feat part or a nested Selection.
    private void compareFeature(String w, JsonNode seed, FeatureDTO dto, int level) {
        assertThat(dto.getName()).as(w).isEqualTo(seed.get("name").asText());
        assertThat(dto.getLevel()).as("%s level", w).isEqualTo(level);
        assertThat(dto.getKind().name()).as("%s kind", w).isEqualTo(seed.get("kind").asText());
        assertThat(dto.getDescription()).as("%s description", w).isEqualTo(text(seed, "description"));
        compareUses(w, seed.get("uses"), dto);
        compareSelection(w, seed.get("selection"), dto, level);
        compareActions(w, seed.get("actions"), dto.getActions());
        comparePassives(w, seed.get("passives"), dto.getPassives());

        JsonNode options = seed.get("options");
        assertThat(dto.getOptions()).as("%s options", w).hasSize(options.size());
        for (int i = 0; i < options.size(); i++) {
            JsonNode o = options.get(i);
            FeatureDTO od = dto.getOptions().get(i);
            String ow = o.get("sourceKey").asText();
            assertThat(od.getName()).as(ow).isEqualTo(o.get("name").asText());
            assertThat(od.getKind().name()).as(ow).isEqualTo("OPTION");
            assertThat(od.getLevel()).as("%s level", ow).isEqualTo(level);
            assertThat(od.getDescription()).as(ow).isEqualTo(text(o, "description"));
            compareUses(ow, o.get("uses"), od);
            compareActions(ow, o.get("actions"), od.getActions());
            comparePassives(ow, o.get("passives"), od.getPassives());
            // Feats D6: an option's nested Selections are its own options.
            JsonNode nested = o.has("selections") ? o.get("selections") : MAPPER.createArrayNode();
            assertThat(od.getOptions()).as("%s nested selections", ow).hasSize(nested.size());
            for (int j = 0; j < nested.size(); j++) {
                compareFeature(nested.get(j).get("sourceKey").asText(), nested.get(j), od.getOptions().get(j), level);
            }
        }
    }

    private static String text(JsonNode node, String field) {
        JsonNode v = node.get(field);
        return v == null || v.isNull() ? null : v.asText();
    }

    private static Integer integer(JsonNode node, String field) {
        JsonNode v = node.get(field);
        return v == null || v.isNull() ? null : v.asInt();
    }

    private static void compareUses(String w, JsonNode uses, FeatureDTO dto) {
        if (uses == null || uses.isNull()) {
            assertThat(dto.getUsesSource()).as("%s uses", w).isNull();
            assertThat(dto.getUseRows()).as("%s use rows", w).isEmpty();
            return;
        }
        assertThat(dto.getUsesSource().name()).as("%s uses source", w).isEqualTo(uses.get("source").asText());
        assertThat(dto.getUsesFlat()).as("%s uses flat", w).isEqualTo(integer(uses, "flat"));
        assertThat(dto.getUsesAbility() == null ? null : dto.getUsesAbility().name()).as("%s uses ability", w)
                .isEqualTo(text(uses, "ability"));
        assertThat(dto.getUsesPerLevelMultiplier()).as("%s multiplier", w).isEqualTo(integer(uses, "perLevelMultiplier"));
        assertThat(dto.getRegainAt().name()).as("%s regainAt", w).isEqualTo(uses.get("regainAt").asText());
        List<String> rows = StreamSupport.stream(uses.get("rows").spliterator(), false)
                .map(r -> r.get("level").asInt() + ":" + integer(r, "maxUses")).toList();
        assertThat(dto.getUseRows()).as("%s use rows", w)
                .extracting(r -> r.getLevel() + ":" + r.getMaxUses()).containsExactlyElementsOf(rows);
    }

    private void compareSelection(String w, JsonNode s, FeatureDTO dto, int level) {
        if (s == null || s.isNull()) {
            assertThat(dto.getSelectionType()).as("%s selection", w).isNull();
            assertThat(dto.getPickCounts()).as("%s pick counts", w).isEmpty();
            return;
        }
        assertThat(dto.getSelectionType().name()).as("%s selection type", w).isEqualTo(s.get("type").asText());
        assertThat(dto.getProficiencyCategory() == null ? null : dto.getProficiencyCategory().name())
                .as("%s proficiency category", w).isEqualTo(text(s, "proficiencyCategory"));
        assertThat(dto.getAbilityPurpose() == null ? null : dto.getAbilityPurpose().name())
                .as("%s ability purpose", w).isEqualTo(text(s, "abilityPurpose"));
        assertThat(dto.isAllowRepeat()).as("%s allowRepeat", w).isEqualTo(s.get("allowRepeat").asBoolean());
        assertThat(dto.getSpellLevel()).as("%s spell level", w).isEqualTo(integer(s, "spellLevel"));
        String spellClass = text(s, "spellClass");
        assertThat(dto.getSpellClassId()).as("%s spell class", w)
                .isEqualTo(spellClass == null ? null : classIds.get(spellClass));
        List<String> abilities = StreamSupport.stream(s.get("abilities").spliterator(), false)
                .map(JsonNode::asText).toList();
        assertThat(dto.getAbilities()).as("%s abilities", w).extracting(Enum::name)
                .containsExactlyInAnyOrderElementsOf(abilities);
        // Feat Selections carry one `picks` (feats D8), stored at level 1.
        List<String> rows = s.has("pickCounts")
                ? StreamSupport.stream(s.get("pickCounts").spliterator(), false)
                        .map(r -> r.get("level").asInt() + ":" + r.get("picks").asInt()).toList()
                : List.of(level + ":" + s.get("picks").asInt());
        assertThat(dto.getPickCounts()).as("%s pick counts", w)
                .extracting(r -> r.getLevel() + ":" + r.getPicks()).containsExactlyElementsOf(rows);
    }

    // Actions and passives have no stored order: compared as sorted signatures.
    private static void compareActions(String w, JsonNode seeds, List<ActionDTO> dtos) {
        List<String> expected = new ArrayList<>();
        for (JsonNode a : seeds) {
            List<String> damages = new ArrayList<>();
            for (JsonNode d : a.get("damages")) {
                List<String> scaling = new ArrayList<>();
                for (JsonNode r : d.get("scalingRows")) {
                    scaling.add(r.get("level").asInt() + ":" + integer(r, "amount") + ":" + text(r, "die") + ":" + integer(r, "flatDamage"));
                }
                damages.add(d.get("amount").asInt() + text(d, "die") + "+" + integer(d, "baseDamage") + " " + text(d, "damageType")
                        + " " + text(d, "valueSource") + " " + text(d, "abilityRef") + " x" + d.get("castQuantity").asInt() + " " + scaling);
            }
            expected.add(String.join("|", a.get("name").asText(), text(a, "description"), text(a, "actionType"),
                    String.valueOf(a.get("attack").asBoolean()), text(a, "mainAbility"), String.valueOf(integer(a, "range")),
                    String.valueOf(integer(a, "durationAmount")), text(a, "durationUnit"),
                    String.valueOf(a.get("useCost").asInt()), damages.stream().sorted().toList().toString()));
        }
        List<String> actual = new ArrayList<>();
        for (ActionDTO a : dtos) {
            List<String> damages = new ArrayList<>();
            for (DamageDTO d : a.getDamages()) {
                List<String> scaling = d.getScalingRows().stream().map(r -> r.getClassLevel() + ":" + r.getAmount() + ":"
                        + (r.getDie() == null ? null : r.getDie().name()) + ":" + r.getFlatDamage()).toList();
                damages.add(d.getAmount() + name(d.getDie()) + "+" + d.getBaseDamage() + " " + name(d.getDamageType())
                        + " " + name(d.getValueSource()) + " " + name(d.getAbilityRef()) + " x" + d.getCastQuantity() + " " + scaling);
            }
            actual.add(String.join("|", a.getName(), a.getDescription(), name(a.getActionType()),
                    String.valueOf(a.isAttack()), name(a.getMainAbility()), String.valueOf(a.getRange()),
                    String.valueOf(a.getDurationAmount()), name(a.getDurationUnit()),
                    String.valueOf(a.getUseCost()), damages.stream().sorted().toList().toString()));
        }
        assertThat(actual).as("%s actions", w).containsExactlyInAnyOrderElementsOf(expected);
    }

    private void comparePassives(String w, JsonNode seeds, List<PassiveDTO> dtos) {
        List<String> expected = new ArrayList<>();
        for (JsonNode p : seeds) {
            List<String> effects = new ArrayList<>();
            for (JsonNode m : p.get("modifications")) {
                effects.add("mod " + text(m, "targetType") + " " + text(m, "adjustableValue") + " " + text(m, "skill") + " "
                        + text(m, "savingThrowAbility") + " " + text(m, "speedType") + " " + text(m, "senseType") + " "
                        + text(m, "type") + " " + text(m, "valueSource") + " " + integer(m, "flatValue") + " "
                        + text(m, "sourceAbility") + " " + text(m, "label"));
            }
            for (JsonNode c : p.get("conditions")) {
                effects.add("cond " + text(c, "condition") + " " + text(c, "mode"));
            }
            for (JsonNode s : p.get("spells")) {
                effects.add("spell " + s.get("spellName").asText().toLowerCase() + " " + text(s, "accessType") + " "
                        + integer(s, "maxUses") + " " + text(s, "regainAt"));
            }
            // Derived-sheet-values D10: every passive carries `proficiencies`.
            for (JsonNode g : p.get("proficiencies")) {
                String target = text(g, "value") != null ? text(g, "value") : text(g, "skill");
                effects.add("PROF|" + text(g, "category") + "|" + target + "|" + text(g, "level") + "|"
                        + g.get("firstClassOnly").asBoolean());
            }
            expected.add(p.get("name").asText() + "|" + p.get("description").asText() + "|" + effects.stream().sorted().toList());
        }
        List<String> actual = new ArrayList<>();
        for (PassiveDTO p : dtos) {
            List<String> effects = new ArrayList<>();
            for (EffectDTO e : p.getEffects()) {
                if (e instanceof ModificationEffectDTO m) {
                    effects.add("mod " + name(m.getTargetType()) + " " + name(m.getAdjustableValue()) + " "
                            + (m.getSkillDefinitionId() == null ? null : skillNames.get(m.getSkillDefinitionId())) + " "
                            + name(m.getSavingThrowAbility()) + " " + name(m.getSpeedType()) + " " + name(m.getSenseType()) + " "
                            + name(m.getType()) + " " + name(m.getValueSource()) + " " + m.getFlatValue() + " "
                            + name(m.getSourceAbility()) + " " + m.getLabel());
                } else if (e instanceof ConditionEffectDTO c) {
                    effects.add("cond " + name(c.getCondition()) + " " + name(c.getMode()));
                } else if (e instanceof SpellEffectDTO s) {
                    effects.add("spell " + spellNames.get(s.getSpellId()) + " " + name(s.getAccessType()) + " "
                            + s.getMaxUses() + " " + name(s.getRegainAt()));
                } else if (e instanceof ProficiencyEffectDTO g) {
                    String target = g.getValue() != null ? g.getValue()
                            : g.getSkillDefinitionId() == null ? null : skillNames.get(g.getSkillDefinitionId());
                    effects.add("PROF|" + name(g.getCategory()) + "|" + target + "|" + name(g.getLevel()) + "|"
                            + g.isFirstClassOnly());
                } else {
                    effects.add("unexpected " + e.getClass().getSimpleName());
                }
            }
            actual.add(p.getName() + "|" + p.getDescription() + "|" + effects.stream().sorted().toList());
        }
        assertThat(actual).as("%s passives", w).containsExactlyInAnyOrderElementsOf(expected);
    }

    private static String name(Enum<?> e) {
        return Objects.toString(e == null ? null : e.name(), null);
    }
}
