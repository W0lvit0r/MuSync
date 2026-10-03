package org.wolvitor.CharacterSheet.services;

import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.wolvitor.CharacterSheet.entities.SkillDefinition;
import org.wolvitor.CharacterSheet.repos.SkillDefinitionRepository;
import org.wolvitor.Classes.entities.CharacterClass;
import org.wolvitor.Classes.entities.Feat;
import org.wolvitor.Classes.entities.Feature;
import org.wolvitor.Classes.entities.Species;
import org.wolvitor.Classes.entities.Subclass;
import org.wolvitor.Classes.repos.CharacterClassRepository;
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
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class CharacterCatalogService {

    private final CampaignRepository campaignRepository;
    private final CharacterClassRepository characterClassRepository;
    private final SubclassCatalog subclassCatalog;
    private final SpeciesCatalog speciesCatalog;
    private final SkillDefinitionRepository skillDefinitionRepository;
    private final FeatCatalog featCatalog;
    private final SpellRepository spellRepository;
    private final ClassSpellLists classSpellLists;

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
        CharacterCatalogDTO dto = new CharacterCatalogDTO();
        dto.setClasses(visible.stream().map(cls -> {
            CatalogClassDTO classDto = toDto(cls, campaignId, readable);
            if (cls.isGlobal()) classDto.setReplacedById(replacedBy.get(cls.getId()));
            return classDto;
        }).toList());
        dto.setSpecies(speciesCatalog.visible(campaignId).stream().map(this::toDto).toList());
        dto.setSkills(skillDefinitionRepository.findStandard().stream()
                .sorted(Comparator.comparing(SkillDefinition::getName))
                .map(def -> new CatalogSkillDTO(def.getId(), def.getName()))
                .toList());
        dto.setFeats(featCatalog.visible(campaignId).stream().map(CharacterCatalogService::toDto).toList());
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
        return new CatalogSpellDTO(spell.getId(), spell.getName(), spell.getLevel(), spell.getSchool(),
                spell.isRitual(), spell.isAttackRoll(), spell.getCampaignId() != null,
                classIds.stream().sorted().toList());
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

    // B2b P3: the caster progression is set and not NONE.
    private static boolean spellcaster(CasterProgression progression) {
        return progression != null && progression != CasterProgression.NONE;
    }

    private CatalogClassDTO toDto(CharacterClass cls, Long campaignId, List<Subclass> readable) {
        CatalogClassDTO dto = new CatalogClassDTO();
        dto.setId(cls.getId());
        dto.setName(cls.getName());
        dto.setHomebrew(!cls.isGlobal());
        dto.setHitDie(cls.getHitDie());
        dto.setSubclassChoiceLevel(subclassCatalog.selectionFeature(cls).map(Feature::getLevel).orElse(null));
        dto.setFeatures(features(cls.getFeatures()));
        dto.setSubclasses(subclassCatalog.effectiveSet(cls, campaignId, readable).stream()
                .map(SubclassCatalog.EffectiveSubclass::subclass)
                .map(sub -> new CatalogSubclassDTO(sub.getId(), sub.getName(), !sub.isGlobal(), features(sub.getFeatures()),
                        spellcaster(sub.getCasterProgression())))
                .toList());
        dto.setSpellcaster(spellcaster(cls.getCasterProgression()));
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
