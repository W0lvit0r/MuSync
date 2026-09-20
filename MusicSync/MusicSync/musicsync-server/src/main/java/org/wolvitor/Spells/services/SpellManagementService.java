package org.wolvitor.Spells.services;

import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import org.wolvitor.CharacterSheet.repos.CharacterSpellRepository;
import org.wolvitor.Classes.entities.Damage;
import org.wolvitor.Classes.repos.SpellEffectRepository;
import org.wolvitor.Spells.entities.Spell;
import org.wolvitor.Spells.entities.SpellUpcastRow;
import org.wolvitor.Spells.repos.SpellListRepository;
import org.wolvitor.Spells.repos.SpellRepository;
import org.wolvitor.Spells.repos.SpellSpecifications;
import org.wolvitor.common.entitites.Campaign;
import org.wolvitor.common.repos.CampaignRepository;
import org.wolvitor.common.utils.CampaignAuthUtils;
import org.wolvitor.dtos.PageDTO;
import org.wolvitor.dtos.Spells.SpellDTO;
import org.wolvitor.dtos.Spells.SpellDamageDTO;
import org.wolvitor.dtos.Spells.SpellRequestDTO;
import org.wolvitor.dtos.Spells.SpellSummaryDTO;
import org.wolvitor.dtos.Spells.SpellUpcastRowDTO;
import org.wolvitor.enums.SpellSchool;
import org.wolvitor.enums.ValueSource;

import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

@Service
@RequiredArgsConstructor
public class SpellManagementService {

    private final SpellRepository spellRepository;
    private final CampaignRepository campaignRepository;
    private final SpellListRepository spellListRepository;
    private final CharacterSpellRepository characterSpellRepository;
    // Cross-module read-only dependency on Classes, purely so deleteSpell can
    // answer 409 instead of letting the spell_effects.spell_id FK throw.
    // SpellEffect already depends on Spell in the other direction and both
    // live in musicsync-server, so there's no build-level cycle.
    private final SpellEffectRepository spellEffectRepository;

    static final int MAX_PAGE_SIZE = 100;
    static final Sort SPELL_ORDER = Sort.by(Sort.Order.asc("level"), Sort.Order.asc("name").ignoreCase(), Sort.Order.asc("id"));

    public ResponseEntity<?> searchSpells(Long campaignId, Long userId, String name, Integer level, SpellSchool school, int page, int size) {
        Optional<Campaign> campaignOptional = campaignRepository.findById(campaignId);
        if (campaignOptional.isEmpty()) {
            return ResponseEntity.notFound().build();
        }
        // Membership, not DM-ship -- players need to browse the campaign's
        // spells. Without this check any authenticated caller could read any
        // campaign's private homebrew spells by iterating campaignId.
        if (!CampaignAuthUtils.isMember(campaignOptional.get(), userId)) {
            return forbidden("only members of this campaign can search its spells");
        }
        if (page < 0) {
            return badRequest("page must be 0 or greater");
        }
        if (size < 1 || size > MAX_PAGE_SIZE) {
            return badRequest("size must be between 1 and " + MAX_PAGE_SIZE);
        }

        Page<Spell> result = spellRepository.findAll(
                SpellSpecifications.search(campaignId, name, level, school),
                PageRequest.of(page, size, SPELL_ORDER));
        List<SpellDTO> content = result.getContent().stream().map(SpellManagementService::toDto).toList();
        return ResponseEntity.ok(new PageDTO<>(content, result.getNumber(), result.getSize(),
                result.getTotalElements(), result.getTotalPages()));
    }

    // Unpaged on purpose: pickers (e.g. the passive Effect editor) need every
    // accessible spell's id/name at once. The rows are slim, so this doesn't
    // bring back the payload problem the paged search solves.
    public ResponseEntity<?> getSpellSummaries(Long campaignId, Long userId) {
        Optional<Campaign> campaignOptional = campaignRepository.findById(campaignId);
        if (campaignOptional.isEmpty()) {
            return ResponseEntity.notFound().build();
        }
        if (!CampaignAuthUtils.isMember(campaignOptional.get(), userId)) {
            return forbidden("only members of this campaign can list its spells");
        }

        List<SpellSummaryDTO> summaries = spellRepository
                .findByCampaignIdIsNullOrCampaignId(campaignId, SPELL_ORDER).stream()
                .map(spell -> new SpellSummaryDTO(spell.getId(), spell.getCampaignId(),
                        spell.getName(), spell.getLevel()))
                .toList();
        return ResponseEntity.ok(summaries);
    }

    public ResponseEntity<?> createSpell(Long campaignId, Long userId, SpellRequestDTO request) {
        Optional<Campaign> campaignOptional = campaignRepository.findById(campaignId);
        if (campaignOptional.isEmpty()) {
            return ResponseEntity.notFound().build();
        }
        if (!CampaignAuthUtils.isDungeonMaster(campaignOptional.get(), userId)) {
            return forbidden("only the campaign's DM can create spells");
        }
        if (request.getName() == null || request.getName().isBlank()) {
            return badRequest("name is required");
        }
        if (spellRepository.existsByCampaignIdAndNameIgnoreCase(campaignId, request.getName())) {
            return ResponseEntity.status(HttpStatus.CONFLICT)
                    .body(Map.of("message", "a spell named '" + request.getName() + "' already exists in this campaign"));
        }

        Spell saved = spellRepository.save(fromRequest(campaignId, request));
        return ResponseEntity.status(HttpStatus.CREATED).body(toDto(saved));
    }

    public ResponseEntity<?> updateSpell(Long campaignId, Long userId, Long spellId, SpellRequestDTO request) {
        Optional<Campaign> campaignOptional = campaignRepository.findById(campaignId);
        if (campaignOptional.isEmpty()) {
            return ResponseEntity.notFound().build();
        }
        if (!CampaignAuthUtils.isDungeonMaster(campaignOptional.get(), userId)) {
            return forbidden("only the campaign's DM can edit spells");
        }
        if (request.getName() == null || request.getName().isBlank()) {
            return badRequest("name is required");
        }

        Optional<Spell> spellOptional = findHomebrewInCampaign(campaignId, spellId);
        if (spellOptional.isEmpty()) {
            return ResponseEntity.notFound().build();
        }
        Spell existing = spellOptional.get();
        if (!existing.getName().equalsIgnoreCase(request.getName())
                && spellRepository.existsByCampaignIdAndNameIgnoreCase(campaignId, request.getName())) {
            return ResponseEntity.status(HttpStatus.CONFLICT)
                    .body(Map.of("message", "a spell named '" + request.getName() + "' already exists in this campaign"));
        }

        applyRequest(existing, request);
        Spell saved = spellRepository.save(existing);
        return ResponseEntity.ok(toDto(saved));
    }

    public ResponseEntity<?> deleteSpell(Long campaignId, Long userId, Long spellId) {
        Optional<Campaign> campaignOptional = campaignRepository.findById(campaignId);
        if (campaignOptional.isEmpty()) {
            return ResponseEntity.notFound().build();
        }
        if (!CampaignAuthUtils.isDungeonMaster(campaignOptional.get(), userId)) {
            return forbidden("only the campaign's DM can delete spells");
        }

        Optional<Spell> spellOptional = findHomebrewInCampaign(campaignId, spellId);
        if (spellOptional.isEmpty()) {
            return ResponseEntity.notFound().build();
        }
        // Deliberately a 409, not a cascade: silently stripping the spell out
        // of a DM's SpellLists or deleting a player's CharacterSpell rows
        // would be destructive behaviour nobody asked for. Make the caller
        // resolve the reference first.
        if (spellListRepository.existsBySpells_Id(spellOptional.get().getId())) {
            return ResponseEntity.status(HttpStatus.CONFLICT)
                    .body(Map.of("message", "this spell is still referenced by one or more spell lists; remove it from those lists first"));
        }
        if (characterSpellRepository.existsBySpell_Id(spellOptional.get().getId())) {
            return ResponseEntity.status(HttpStatus.CONFLICT)
                    .body(Map.of("message", "this spell is still known or prepared by one or more characters"));
        }
        if (spellEffectRepository.existsBySpell_Id(spellOptional.get().getId())) {
            return ResponseEntity.status(HttpStatus.CONFLICT)
                    .body(Map.of("message", "this spell is still referenced by one or more class passives; remove those effects first"));
        }
        spellRepository.delete(spellOptional.get());
        return ResponseEntity.ok().build();
    }

    // Only ever matches homebrew spells (campaignId set) -- a global spell
    // (campaignId == null) can never satisfy this filter, which is exactly
    // the point: there is no endpoint that edits/deletes a global spell,
    // only the importer writes those.
    private Optional<Spell> findHomebrewInCampaign(Long campaignId, Long spellId) {
        return spellRepository.findById(spellId)
                .filter(spell -> campaignId.equals(spell.getCampaignId()));
    }

    private Spell fromRequest(Long campaignId, SpellRequestDTO request) {
        Spell spell = new Spell();
        spell.setCampaignId(campaignId);
        applyRequest(spell, request);
        return spell;
    }

    private void applyRequest(Spell spell, SpellRequestDTO request) {
        spell.setName(request.getName());
        spell.setLevel(request.getLevel());
        spell.setSchool(request.getSchool());
        spell.setCastingTime(request.getCastingTime());
        spell.setCastingTimeAmount(request.getCastingTimeAmount());
        spell.setRangeType(request.getRangeType());
        spell.setRangeFeet(request.getRangeFeet());
        spell.setAreaOfEffectShape(request.getAreaOfEffectShape());
        spell.setAreaOfEffectSize(request.getAreaOfEffectSize());
        spell.setAreaOfEffectSize2(request.getAreaOfEffectSize2());
        spell.setVerbalComponent(request.isVerbalComponent());
        spell.setSomaticComponent(request.isSomaticComponent());
        spell.setMaterialComponent(request.isMaterialComponent());
        spell.setMaterialDescription(request.getMaterialDescription());
        spell.setConcentration(request.isConcentration());
        spell.setRitual(request.isRitual());
        spell.setDuration(request.getDuration());
        spell.setDurationUnit(request.getDurationUnit());
        spell.setDescription(request.getDescription());
        spell.setHigherLevelDescription(request.getHigherLevelDescription());
        // Partial-update semantics, same reasoning as damages below:
        // buildSpellRequest doesn't send either field yet, so "absent" must
        // mean "leave unchanged," not "reset to the Java default." See the
        // field comments on SpellRequestDTO.attackRoll/saveAbility.
        spell.setAttackRoll(sentOr(request.getAttackRoll(), spell.isAttackRoll()));
        spell.setSaveAbility(sentOrCleared(request.getSaveAbility(), spell.getSaveAbility()));
        // Same absent-vs-explicit shape as attackRoll: buildSpellRequest
        // doesn't send this field either, and there's no distinct "clear"
        // state for it, so sentOr (not sentOrCleared) is the right helper.
        spell.setTargetCount(sentOr(request.getTargetCount(), spell.getTargetCount()));
        applyDamages(spell, request.getDamages());
        applyUpcastRows(spell, request.getUpcastRows());
    }

    // sent == null: the field was absent, keep what's already there.
    private static <T> T sentOr(T sent, T current) {
        return sent != null ? sent : current;
    }

    // sent == null: the field was absent, keep what's already there.
    // sent.isEmpty(): it was explicitly sent as null, clear it.
    private static <T> T sentOrCleared(Optional<T> sent, T current) {
        return sent != null ? sent.orElse(null) : current;
    }

    // null vs. empty is load-bearing here: null means "the caller didn't
    // send a damages key at all," which SpellRequestDTO.damages (no field
    // initializer, see there) is what makes representable, and must leave
    // the spell's existing damage rows untouched -- buildSpellRequest
    // (src/pages/DmSpace/Spells/spellForm.ts) predates this field and never
    // sends it, so every plain rename/edit takes this path. An explicit
    // empty list still means "the DM removed every damage row," and must
    // clear. Only once a request actually carries a list do we touch the
    // collection -- and because damages is orphanRemoval = true, that
    // collection is cleared in place rather than replaced, since assigning
    // a fresh List to a Hibernate-managed collection throws at runtime.
    private void applyDamages(Spell spell, List<SpellDamageDTO> requested) {
        if (requested == null) {
            return;
        }
        spell.getDamages().clear();
        for (SpellDamageDTO row : requested) {
            Damage damage = new Damage();
            damage.setSpell(spell);
            damage.setDie(row.getDie());
            damage.setAmount(row.getAmount());
            damage.setBaseDamage(row.getBaseDamage());
            damage.setDamageType(row.getDamageType());
            damage.setValueSource(row.getValueSource() == null ? ValueSource.FLAT : row.getValueSource());
            damage.setAbilityRef(row.getAbilityRef());
            damage.setCastQuantity(row.getCastQuantity() == null ? 1 : row.getCastQuantity());
            if (!damage.hasExactlyOneOwner()) {
                throw new IllegalStateException("A spell damage row must have exactly one owner");
            }
            spell.getDamages().add(damage);
        }
    }

    // Same null-vs-empty shape as applyDamages, for the same reason:
    // buildSpellRequest never sends an "upcastRows" key, so
    // SpellRequestDTO.upcastRows (no field initializer, see there) must
    // stay null on that path and leave the spell's rows untouched. The
    // null check runs BEFORE the clear() -- reversing that order would
    // wipe every stored row on every edit through that caller, which is
    // exactly the bug this shape exists to avoid. An explicit empty list
    // still means "the DM removed every upcast row," and does clear.
    private void applyUpcastRows(Spell spell, List<SpellUpcastRowDTO> requested) {
        if (requested == null) {
            return;
        }
        spell.getUpcastRows().clear();
        Set<Integer> seenLevels = new HashSet<>();
        for (SpellUpcastRowDTO row : requested) {
            if (!seenLevels.add(row.getLevel())) {
                throw new IllegalArgumentException("Duplicate upcast row for level " + row.getLevel());
            }
            SpellUpcastRow entity = new SpellUpcastRow();
            entity.setSpell(spell);
            entity.setLevel(row.getLevel());
            entity.setDieAmount(row.getDieAmount());
            entity.setDieType(row.getDieType());
            entity.setFlatDamage(row.getFlatDamage());
            entity.setQuantityOfCasts(row.getQuantityOfCasts());
            entity.setTargetCount(row.getTargetCount());
            entity.setDuration(row.getDuration());
            entity.setDurationUnit(row.getDurationUnit());
            entity.setAreaSize(row.getAreaSize());
            entity.setConcentration(row.getConcentration());
            spell.getUpcastRows().add(entity);
        }
    }

    public static SpellDTO toDto(Spell spell) {
        SpellDTO dto = new SpellDTO();
        dto.setId(spell.getId());
        dto.setCampaignId(spell.getCampaignId());
        dto.setName(spell.getName());
        dto.setLevel(spell.getLevel());
        dto.setSchool(spell.getSchool());
        dto.setCastingTime(spell.getCastingTime());
        dto.setCastingTimeAmount(spell.getCastingTimeAmount());
        dto.setRangeType(spell.getRangeType());
        dto.setRangeFeet(spell.getRangeFeet());
        dto.setAreaOfEffectShape(spell.getAreaOfEffectShape());
        dto.setAreaOfEffectSize(spell.getAreaOfEffectSize());
        dto.setAreaOfEffectSize2(spell.getAreaOfEffectSize2());
        dto.setVerbalComponent(spell.isVerbalComponent());
        dto.setSomaticComponent(spell.isSomaticComponent());
        dto.setMaterialComponent(spell.isMaterialComponent());
        dto.setMaterialDescription(spell.getMaterialDescription());
        dto.setConcentration(spell.isConcentration());
        dto.setRitual(spell.isRitual());
        dto.setDuration(spell.getDuration());
        dto.setDurationUnit(spell.getDurationUnit());
        dto.setDescription(spell.getDescription());
        dto.setHigherLevelDescription(spell.getHigherLevelDescription());
        dto.setAttackRoll(spell.isAttackRoll());
        dto.setSaveAbility(spell.getSaveAbility());
        dto.setClassification(spell.getClassification());
        dto.setDamages(spell.getDamages().stream().map(SpellManagementService::toDamageDto).toList());
        dto.setTargetCount(spell.getTargetCount());
        dto.setUpcastRows(spell.getUpcastRows().stream()
                // Sorted here as well as by @OrderBy: a spell built in
                // memory (tests, the importer) has not been through a
                // database read, so its collection order is whatever the
                // caller appended.
                .sorted(Comparator.comparingInt(SpellUpcastRow::getLevel))
                .map(SpellManagementService::toUpcastRowDto)
                .toList());
        return dto;
    }

    private static SpellDamageDTO toDamageDto(Damage damage) {
        return new SpellDamageDTO(
                damage.getId(),
                damage.getDie(),
                damage.getAmount(),
                damage.getBaseDamage(),
                damage.getDamageType(),
                damage.getValueSource(),
                damage.getAbilityRef(),
                damage.getCastQuantity());
    }

    private static SpellUpcastRowDTO toUpcastRowDto(SpellUpcastRow row) {
        return new SpellUpcastRowDTO(
                row.getId(),
                row.getLevel(),
                row.getDieAmount(),
                row.getDieType(),
                row.getFlatDamage(),
                row.getQuantityOfCasts(),
                row.getTargetCount(),
                row.getDuration(),
                row.getDurationUnit(),
                row.getAreaSize(),
                row.getConcentration());
    }

    private ResponseEntity<?> badRequest(String message) {
        return ResponseEntity.badRequest().body(Map.of("message", message));
    }

    private ResponseEntity<?> forbidden(String message) {
        return ResponseEntity.status(HttpStatus.FORBIDDEN).body(Map.of("message", message));
    }
}
