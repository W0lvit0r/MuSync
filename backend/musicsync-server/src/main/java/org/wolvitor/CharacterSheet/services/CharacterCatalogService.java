package org.wolvitor.CharacterSheet.services;

import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.wolvitor.CharacterSheet.entities.ClassSpellBudget;
import org.wolvitor.CharacterSheet.entities.SkillDefinition;
import org.wolvitor.CharacterSheet.repos.ClassSpellBudgetRepository;
import org.wolvitor.Spells.services.SpellManagementService;
import org.wolvitor.dtos.CharacterSheet.CatalogSpellLimitDTO;
import org.wolvitor.enums.PreparedFormula;
import org.wolvitor.CharacterSheet.repos.SkillDefinitionRepository;
import org.wolvitor.Classes.entities.Background;
import org.wolvitor.Classes.entities.CharacterClass;
import org.wolvitor.Classes.entities.Feat;
import org.wolvitor.Classes.entities.Feature;
import org.wolvitor.Classes.entities.Species;
import org.wolvitor.Classes.entities.Subclass;
import org.wolvitor.Classes.repos.CharacterClassRepository;
import org.wolvitor.Classes.services.BackgroundCatalog;
import org.wolvitor.dtos.Backgrounds.BackgroundItemDTO;
import org.wolvitor.dtos.CharacterSheet.CatalogBackgroundDTO;
import org.wolvitor.Classes.services.FeatCatalog;
import org.wolvitor.Classes.services.FeatService;
import org.wolvitor.Classes.services.FeatureDtoMapper;
import org.wolvitor.dtos.CharacterSheet.CatalogFeatDTO;
import org.wolvitor.enums.CasterProgression;
import org.wolvitor.Classes.services.SpeciesCatalog;
import org.wolvitor.Classes.services.SubclassCatalog;
import org.wolvitor.Inventory.services.CharacterInventoryService;
import org.wolvitor.Spells.entities.Spell;
import org.wolvitor.Spells.repos.SpellRepository;
import org.wolvitor.Spells.services.ClassSpellLists;
import org.springframework.data.domain.Sort;
import org.wolvitor.common.entitites.Campaign;
import org.wolvitor.common.repos.CampaignRepository;
import org.wolvitor.common.utils.CampaignAuthUtils;
import org.wolvitor.dtos.CharacterSheet.CatalogClassDTO;
import org.wolvitor.dtos.CharacterSheet.CatalogSkillDTO;
import org.wolvitor.dtos.CharacterSheet.CatalogSpellDTO;
import org.wolvitor.dtos.CharacterSheet.CatalogSpeciesDTO;
import org.wolvitor.dtos.CharacterSheet.CatalogSubclassDTO;
import org.wolvitor.dtos.CharacterSheet.CharacterCatalogDTO;
import org.wolvitor.dtos.Classes.FeatureDTO;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.IntFunction;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

@Service
@RequiredArgsConstructor
public class CharacterCatalogService {

    private final CampaignRepository campaignRepository;
    private final CharacterClassRepository characterClassRepository;
    private final SubclassCatalog subclassCatalog;
    private final SpeciesCatalog speciesCatalog;
    private final SkillDefinitionRepository skillDefinitionRepository;
    private final FeatCatalog featCatalog;
    private final BackgroundCatalog backgroundCatalog;
    private final SpellRepository spellRepository;
    private final ClassSpellLists classSpellLists;
    private final ClassSpellBudgetRepository classSpellBudgetRepository;
    private final SpellSlotCalculator spellSlotCalculator;

    private static final int MAX_LEVEL = 20;

    // Part A C10: what the editor needs, readable by every campaign member
    // (the DM-space list routes stay DM-only).
    @Transactional(readOnly = true)
    public ResponseEntity<?> catalog(Long campaignId, Long userId) {
        Optional<Campaign> campaign = campaignRepository.findById(campaignId);
        if (campaign.isEmpty()) {
            return ResponseEntity.notFound().build();
        }
        if (!CampaignAuthUtils.isMember(campaign.get(), userId)) {
            return CharacterInventoryService.forbidden("only members of this campaign can create characters");
        }
        List<CharacterClass> own = characterClassRepository.findByCampaignId(campaignId);
        // Amended P2: a replaced global stays listed (existing links remain
        // valid, matching the validator) and carries its replacement's id.
        Map<Long, Long> replacedBy = own.stream()
                .filter(cls -> cls.getReplacesClass() != null)
                .collect(Collectors.toMap(cls -> cls.getReplacesClass().getId(), CharacterClass::getId,
                        (first, second) -> first));
        List<CharacterClass> visible = new ArrayList<>(characterClassRepository.findGlobalClasses());
        own.stream().sorted(Comparator.comparing(CharacterClass::getName)).forEach(visible::add);
        List<Subclass> readable = subclassCatalog.readable(campaignId);
        BudgetTables tables = budgetTables(visible, readable);
        CharacterCatalogDTO dto = new CharacterCatalogDTO();
        dto.setClasses(visible.stream().map(cls -> {
            CatalogClassDTO classDto = toDto(cls, campaignId, readable, tables);
            if (cls.isGlobal()) classDto.setReplacedById(replacedBy.get(cls.getId()));
            return classDto;
        }).toList());
        dto.setSpecies(speciesCatalog.visible(campaignId).stream().map(this::toDto).toList());
        dto.setSkills(skillDefinitionRepository.findStandard().stream()
                .sorted(Comparator.comparing(SkillDefinition::getName))
                .map(def -> new CatalogSkillDTO(def.getId(), def.getName()))
                .toList());
        dto.setFeats(featCatalog.visible(campaignId).stream().map(CharacterCatalogService::toDto).toList());
        dto.setBackgrounds(backgroundCatalog.visible(campaignId).stream().map(CharacterCatalogService::toDto).toList());
        return ResponseEntity.ok(dto);
    }

    // B3a: the campaign's visible spells (globals and its own homebrew) for
    // the editor's spell choices, readable by every member. The class map is
    // two-to-four statements for the whole list, never one per spell.
    @Transactional(readOnly = true)
    public ResponseEntity<?> spells(Long campaignId, Long userId) {
        Optional<Campaign> campaign = campaignRepository.findById(campaignId);
        if (campaign.isEmpty()) {
            return ResponseEntity.notFound().build();
        }
        if (!CampaignAuthUtils.isMember(campaign.get(), userId)) {
            return CharacterInventoryService.forbidden("only members of this campaign can read the spell list");
        }
        Map<Long, Set<Long>> classIdsBySpell = classSpellLists.classIdsBySpell(campaignId);
        List<CatalogSpellDTO> spells = spellRepository
                .findByCampaignIdIsNullOrCampaignId(campaignId,
                        Sort.by("level").and(Sort.by("name")).and(Sort.by("id")))
                .stream()
                .map(spell -> toDto(spell, classIdsBySpell.getOrDefault(spell.getId(), Set.of())))
                .toList();
        return ResponseEntity.ok(spells);
    }

    private static CatalogSpellDTO toDto(Spell spell, Set<Long> classIds) {
        CatalogSpellDTO dto = new CatalogSpellDTO();
        dto.setId(spell.getId());
        dto.setName(spell.getName());
        dto.setLevel(spell.getLevel());
        dto.setSchool(spell.getSchool());
        dto.setRitual(spell.isRitual());
        dto.setAttackRoll(spell.isAttackRoll());
        dto.setHomebrew(spell.getCampaignId() != null);
        dto.setConcentration(spell.isConcentration());
        dto.setClassIds(classIds.stream().sorted().toList());
        return dto;
    }

    // B3b: one spell in full (the editor's spell detail), readable by every
    // member. A spell of another campaign is as unknown as a missing one.
    @Transactional(readOnly = true)
    public ResponseEntity<?> spell(Long campaignId, Long userId, Long spellId) {
        Optional<Campaign> campaign = campaignRepository.findById(campaignId);
        if (campaign.isEmpty()) {
            return ResponseEntity.notFound().build();
        }
        if (!CampaignAuthUtils.isMember(campaign.get(), userId)) {
            return CharacterInventoryService.forbidden("only members of this campaign can read the spell list");
        }
        return spellRepository.findById(spellId)
                .filter(spell -> spell.getCampaignId() == null || spell.getCampaignId().equals(campaignId))
                .<ResponseEntity<?>>map(spell -> ResponseEntity.ok(SpellManagementService.toDto(spell)))
                .orElseGet(() -> ResponseEntity.notFound().build());
    }

    // B2b: mapped as the DM feat routes map a feat (FeatService.toDto).
    private static CatalogFeatDTO toDto(Feat feat) {
        CatalogFeatDTO dto = new CatalogFeatDTO();
        dto.setId(feat.getId());
        dto.setName(feat.getName());
        dto.setHomebrew(!feat.isGlobal());
        dto.setDescription(feat.getDescription());
        dto.setRepeatable(feat.isRepeatable());
        dto.setPrerequisites(feat.getPrerequisites().stream().map(FeatService::prerequisiteDto).toList());
        dto.setFeatures(feat.getFeatures().stream().map(FeatureDtoMapper::toDto).toList());
        return dto;
    }

    private static CatalogBackgroundDTO toDto(Background background) {
        CatalogBackgroundDTO dto = new CatalogBackgroundDTO();
        dto.setId(background.getId());
        dto.setName(background.getName());
        dto.setHomebrew(!background.isGlobal());
        dto.setDescription(background.getDescription());
        dto.setGold(background.getGold());
        dto.setFeatures(features(background.getFeatures()));
        dto.setEquipment(background.getEquipment().stream().map(row -> {
            CatalogBackgroundDTO.EquipmentRow rowDto = new CatalogBackgroundDTO.EquipmentRow();
            rowDto.setQuantity(row.getQuantity());
            rowDto.setLabel(row.getLabel());
            rowDto.setItems(row.getItems().stream().map(item -> {
                BackgroundItemDTO itemDto = new BackgroundItemDTO();
                itemDto.setId(item.getId());
                itemDto.setName(item.getName());
                return itemDto;
            }).toList());
            return rowDto;
        }).toList());
        return dto;
    }

    // B2b P3: the caster progression is set and not NONE.
    private static boolean spellcaster(CasterProgression progression) {
        return progression != null && progression != CasterProgression.NONE;
    }

    // The budget rows of the whole catalogue, read in two statements however
    // many classes cast: the rows of every class (a class's OWN rows are the
    // ones with no subclass) and the rows scoped to a readable subclass,
    // whether it casts or not (looked up by subclass id alone, as
    // ClassSpellRules.budgetRow does).
    private record BudgetTables(Map<Long, Map<Integer, ClassSpellBudget>> byClass,
                                Map<Long, Map<Integer, ClassSpellBudget>> bySubclass) {
    }

    private BudgetTables budgetTables(List<CharacterClass> classes, List<Subclass> subclasses) {
        List<Long> classIds = classes.stream().map(CharacterClass::getId).toList();
        Map<Long, Map<Integer, ClassSpellBudget>> byClass = new HashMap<>();
        for (ClassSpellBudget row : classSpellBudgetRepository.findByCharacterClass_IdIn(classIds)) {
            if (row.getSubclass() == null) {
                byClass.computeIfAbsent(row.getCharacterClass().getId(), id -> new HashMap<>())
                        .putIfAbsent(row.getClassLevel(), row);
            }
        }
        List<Long> subclassIds = subclasses.stream().map(Subclass::getId).toList();
        Map<Long, Map<Integer, ClassSpellBudget>> bySubclass = new HashMap<>();
        for (ClassSpellBudget row : classSpellBudgetRepository.findBySubclass_IdInAndClassLevelIn(
                subclassIds, IntStream.rangeClosed(1, MAX_LEVEL).boxed().toList())) {
            bySubclass.computeIfAbsent(row.getSubclass().getId(), id -> new HashMap<>())
                    .putIfAbsent(row.getClassLevel(), row);
        }
        return new BudgetTables(byClass, bySubclass);
    }

    // B3b P4: the 20 rows of a class that casts, empty when it does not.
    private List<CatalogSpellLimitDTO> classLimits(CharacterClass cls, PreparedFormula formula,
                                                   Map<Integer, ClassSpellBudget> ownRows) {
        if (!spellcaster(cls.getCasterProgression())) {
            return List.of();
        }
        return limitRows(cls.getCasterProgression(), formula, ownRows::get);
    }

    // The 20 rows of a subclass listed under `cls`, as the server answers for
    // a class entry of that class and subclass: the progression is the
    // subclass's when it is set (NONE included: rows with highest level 0),
    // else the class's (CasterProgressionResolver); the numbers of a level are
    // the subclass's row, else the class's own (ClassSpellRules.rowFor).
    // Empty when the subclass has neither a progression nor a row of its own:
    // every level would repeat the class's rows, and the client uses those.
    private List<CatalogSpellLimitDTO> subclassLimits(Subclass sub, CharacterClass cls, PreparedFormula formula,
                                                      Map<Integer, ClassSpellBudget> subclassRows,
                                                      Map<Integer, ClassSpellBudget> classOwnRows) {
        if (sub.getCasterProgression() == null && subclassRows.isEmpty()) {
            return List.of();
        }
        CasterProgression progression = sub.getCasterProgression() != null ? sub.getCasterProgression()
                : cls.getCasterProgression() != null ? cls.getCasterProgression() : CasterProgression.NONE;
        return limitRows(progression, formula,
                level -> ClassSpellRules.rowFor(subclassRows.get(level), () -> classOwnRows.get(level)));
    }

    // A level without a table row is unknown (null), never a guess; a formula
    // class's spell count is always null here (the client computes it).
    private List<CatalogSpellLimitDTO> limitRows(CasterProgression progression, PreparedFormula formula,
                                                 IntFunction<ClassSpellBudget> rowAt) {
        return IntStream.rangeClosed(1, MAX_LEVEL).mapToObj(level -> {
            ClassSpellBudget row = rowAt.apply(level);
            return new CatalogSpellLimitDTO(level,
                    row == null ? null : row.getCantripsKnown(),
                    row == null || formula != PreparedFormula.NONE ? null : row.getSpellsKnown(),
                    spellSlotCalculator.maxSpellLevel(progression, level));
        }).toList();
    }

    private CatalogClassDTO toDto(CharacterClass cls, Long campaignId, List<Subclass> readable, BudgetTables tables) {
        PreparedFormula formula = SpellBudgetCalculator.formulaOf(cls);
        Map<Integer, ClassSpellBudget> ownRows = tables.byClass().getOrDefault(cls.getId(), Map.of());
        CatalogClassDTO dto = new CatalogClassDTO();
        dto.setId(cls.getId());
        dto.setName(cls.getName());
        dto.setHomebrew(!cls.isGlobal());
        dto.setHitDie(cls.getHitDie());
        dto.setSubclassChoiceLevel(subclassCatalog.selectionFeature(cls).map(Feature::getLevel).orElse(null));
        dto.setFeatures(features(cls.getFeatures()));
        dto.setSubclasses(subclassCatalog.effectiveSet(cls, campaignId, readable).stream()
                .map(SubclassCatalog.EffectiveSubclass::subclass)
                .map(sub -> {
                    CatalogSubclassDTO subDto = new CatalogSubclassDTO();
                    subDto.setId(sub.getId());
                    subDto.setName(sub.getName());
                    subDto.setHomebrew(!sub.isGlobal());
                    subDto.setFeatures(features(sub.getFeatures()));
                    subDto.setSpellcaster(spellcaster(sub.getCasterProgression()));
                    // What the save enforces for this class with this
                    // subclass, not what the subclass alone says.
                    subDto.setSpellLimits(subclassLimits(sub, cls, formula,
                            tables.bySubclass().getOrDefault(sub.getId(), Map.of()), ownRows));
                    subDto.setPreparedFormula(formula);
                    subDto.setSpellcastingAbility(sub.getSpellcastingAbility());
                    subDto.setSpellListClassId(sub.getSpellListClass() == null ? null : sub.getSpellListClass().getId());
                    return subDto;
                })
                .toList());
        dto.setSpellcaster(spellcaster(cls.getCasterProgression()));
        dto.setSpellLimits(classLimits(cls, formula, ownRows));
        dto.setPreparedFormula(formula);
        dto.setSpellcastingAbility(cls.getSpellcastingAbility());
        return dto;
    }

    private CatalogSpeciesDTO toDto(Species species) {
        CatalogSpeciesDTO dto = new CatalogSpeciesDTO();
        dto.setId(species.getId());
        dto.setName(species.getName());
        dto.setHomebrew(species.getCampaignId() != null);
        dto.setParentId(species.getParent() == null ? null : species.getParent().getId());
        dto.setSelectable(SpeciesCatalog.isLeaf(species));
        dto.setSizes(species.getSizes().stream().sorted().toList());
        dto.setFeatures(features(species.getFeatures()));
        dto.setSpellcaster(!species.getSpellcastingAbilities().isEmpty());
        return dto;
    }

    private static List<FeatureDTO> features(List<Feature> features) {
        return features == null ? List.of() : features.stream()
                .sorted(Comparator.comparingInt(Feature::getLevel)
                        .thenComparing(Feature::getId, Comparator.nullsLast(Comparator.naturalOrder())))
                .map(FeatureDtoMapper::toDto).toList();
    }
}
