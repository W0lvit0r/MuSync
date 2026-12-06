package org.wolvitor.Spells.services;

import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.wolvitor.CharacterSheet.repos.CharacterFeatPickRepository;
import org.wolvitor.CharacterSheet.repos.CharacterPickRepository;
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
    // Cross-module read-only dependency on CharacterSheet, purely so
    // deleteSpell can answer 409 instead of letting the
    // character_feat_picks.spell_id FK throw (feats D20).
    private final CharacterFeatPickRepository characterFeatPickRepository;
    // The same for character_picks.spell_id (B3a S16).
    private final CharacterPickRepository characterPickRepository;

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
        String upcastRowsError = upcastRowsError(request.getLevel(), request.getUpcastRows());
        if (upcastRowsError != null) {
            return badRequest(upcastRowsError);
        }
        if (spellRepository.existsByCampaignIdAndNameIgnoreCase(campaignId, request.getName())) {
            return ResponseEntity.status(HttpStatus.CONFLICT)
                    .body(Map.of("message", "a spell named '" + request.getName() + "' already exists in this campaign"));
        }

        Spell saved = spellRepository.save(fromRequest(campaignId, request));
        return ResponseEntity.status(HttpStatus.CREATED).body(toDto(saved));
    }

    // @Transactional because applyRequest may flush mid-request (see
    // replaceChildRows): the child-row DELETEs it forces out early must
    // commit or roll back together with the re-INSERTs that follow.
    @Transactional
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
        String upcastRowsError = upcastRowsError(request.getLevel(), request.getUpcastRows());
        if (upcastRowsError != null) {
            return badRequest(upcastRowsError);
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
        // Feats D20: a character's feat picked this spell.
        if (characterFeatPickRepository.existsBySpell_Id(spellOptional.get().getId())) {
            return ResponseEntity.status(HttpStatus.CONFLICT)
                    .body(Map.of("message", "this spell is still picked by one or more characters' feats"));
        }
        // B3a S16: a character picked this spell in a class, subclass or species choice.
        if (characterPickRepository.existsBySpell_Id(spellOptional.get().getId())) {
            return ResponseEntity.status(HttpStatus.CONFLICT)
                    .body(Map.of("message", "this spell is still picked by one or more characters"));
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
        replaceChildRows(spell, request.getDamages(), request.getUpcastRows());
    }

    // Clear THEN FLUSH, then add -- same rule, same reason as
    // SrdSpellSeedApplier.upsert(). Hibernate schedules a managed
    // collection's new-row INSERTs before the orphanRemoval DELETEs owed for
    // the rows clear() removed, all in one flush; a DM edit that re-sends an
    // upcast row at a level the spell already has would therefore INSERT
    // into a (spell_id, level) the old row still occupies and trip
    // spell_upcast_rows_spell_id_level_key. Proven against real Postgres by
    // SpellUpcastEditFlushTest. damages has no unique key but goes through
    // the same clear/flush/add shape for symmetry.
    //
    // A brand-new spell (createSpell, id still null) has nothing to delete,
    // so it skips the flush: flushing there would do nothing useful.
    private void replaceChildRows(Spell spell, List<SpellDamageDTO> damages, List<SpellUpcastRowDTO> upcastRows) {
        if (damages == null && upcastRows == null) {
            return;
        }
        if (damages != null) {
            spell.getDamages().clear();
        }
        if (upcastRows != null) {
            spell.getUpcastRows().clear();
        }
        if (spell.getId() != null) {
            spellRepository.flush();
        }
        addDamages(spell, damages);
        addUpcastRows(spell, upcastRows);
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
    // collection is cleared in place (by replaceChildRows) rather than
    // replaced, since assigning a fresh List to a Hibernate-managed
    // collection throws at runtime.
    private void addDamages(Spell spell, List<SpellDamageDTO> requested) {
        if (requested == null) {
            return;
        }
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

    // Runs BEFORE createSpell/updateSpell touch the spell at all, so a
    // rejected request never leaves it half-updated (see
    // upcastRowsError's callers). spellLevel is the level the spell WILL
    // have after this request (request.getLevel(), a primitive int) --
    // not whatever it was stored as before an update -- since rows must be
    // legal under the level they're about to sit under.
    //
    // Three client-input errors are checked here rather than left to blow
    // up later or silently pass: a null level would NPE unboxing into
    // SpellUpcastRow.level (a primitive int, unlike the boxed
    // SpellUpcastRowDTO.level); a row outside the spell's legal range would
    // otherwise be stored and misread as real upcast data; and a duplicate
    // level would violate the spell_upcast_rows (spell_id, level) unique
    // constraint. All three used to surface as an uncaught exception -- a
    // 500 -- because this codebase's only @RestControllerAdvice
    // (NoteImageExceptionHandler) is scoped to MaxUploadSizeExceededException
    // and isn't a general handler. Returns the message rather than throwing
    // so callers can badRequest(...) it, the same shape as the "name is
    // required" checks above.
    //
    // The legal range depends on spellLevel: a cantrip's rows are keyed by
    // CHARACTER level (2-20, matching Open5e's player_level_2..20), while a
    // levelled spell's rows are keyed by SLOT level (spellLevel + 1 .. 9).
    // A 9th-level spell's range is therefore empty -- it can't be upcast at
    // all -- which the range check below reaches naturally: minLevel (10)
    // is never <= maxLevel (9), so any row fails the bounds test and an
    // empty list is simply never iterated.
    //
    // Only rows actually present in the request are validated -- requested
    // == null (the key was absent) short-circuits above, before spellLevel
    // is even consulted, preserving the absent-means-unchanged contract
    // addUpcastRows relies on.
    //
    // Out of scope, by design: a DM who changes a spell's level WITHOUT
    // sending upcastRows can strand previously-legal rows outside the new
    // range. Nothing here cross-checks stored rows against a new level,
    // because unsent rows are never seen by this method at all.
    private String upcastRowsError(int spellLevel, List<SpellUpcastRowDTO> requested) {
        if (requested == null) {
            return null;
        }
        boolean cantrip = spellLevel == 0;
        int minLevel = cantrip ? 2 : spellLevel + 1;
        int maxLevel = cantrip ? 20 : 9;
        Set<Integer> seenLevels = new HashSet<>();
        for (SpellUpcastRowDTO row : requested) {
            if (row.getLevel() == null) {
                return "every upcast row must have a level";
            }
            if (row.getLevel() < minLevel || row.getLevel() > maxLevel) {
                if (minLevel > maxLevel) {
                    return "a " + ordinal(spellLevel) + "-level spell cannot have upcast rows";
                }
                return "upcast row level " + row.getLevel() + " is outside " + minLevel + "-" + maxLevel
                        + " for a " + (cantrip ? "cantrip" : ordinal(spellLevel) + "-level spell");
            }
            if (!seenLevels.add(row.getLevel())) {
                return "duplicate upcast row for level " + row.getLevel();
            }
        }
        return null;
    }

    // 1st/2nd/3rd/4th... only ever called with a spell's own level (0-9 in
    // practice), so the 11th-13th "always th" exception is dead code today,
    // but it's cheap to keep correct rather than leave a landmine for the
    // day spellLevel's domain grows.
    private static String ordinal(int n) {
        if (n % 100 >= 11 && n % 100 <= 13) {
            return n + "th";
        }
        return switch (n % 10) {
            case 1 -> n + "st";
            case 2 -> n + "nd";
            case 3 -> n + "rd";
            default -> n + "th";
        };
    }

    // Same null-vs-empty shape as addDamages, for the same reason:
    // buildSpellRequest never sends an "upcastRows" key, so
    // SpellRequestDTO.upcastRows (no field initializer, see there) must
    // stay null on that path and leave the spell's rows untouched. The
    // null check in replaceChildRows runs BEFORE the clear() -- reversing
    // that order would wipe every stored row on every edit through that
    // caller, which is exactly the bug this shape exists to avoid. An
    // explicit empty list still means "the DM removed every upcast row,"
    // and does clear.
    //
    // Trusts its input completely, same as addDamages: createSpell and
    // updateSpell both call upcastRowsError(...) and bail out with a 400
    // before either of them reaches this method, so by the time we're here
    // every row already has a non-null, unique level that's in range for
    // the level this same request is about to save the spell at.
    private void addUpcastRows(Spell spell, List<SpellUpcastRowDTO> requested) {
        if (requested == null) {
            return;
        }
        for (SpellUpcastRowDTO row : requested) {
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

    // Built with the no-args constructor plus named setters, not the
    // all-args positional one: six of these eleven fields are same-typed
    // boxed Integers, four of them positionally consecutive, so a
    // transposed pair in a positional call would compile silently and no
    // test would catch it. Named setters are immune to that by
    // construction, matching addUpcastRows' shape on the write side.
    private static SpellUpcastRowDTO toUpcastRowDto(SpellUpcastRow row) {
        SpellUpcastRowDTO dto = new SpellUpcastRowDTO();
        dto.setId(row.getId());
        dto.setLevel(row.getLevel());
        dto.setDieAmount(row.getDieAmount());
        dto.setDieType(row.getDieType());
        dto.setFlatDamage(row.getFlatDamage());
        dto.setQuantityOfCasts(row.getQuantityOfCasts());
        dto.setTargetCount(row.getTargetCount());
        dto.setDuration(row.getDuration());
        dto.setDurationUnit(row.getDurationUnit());
        dto.setAreaSize(row.getAreaSize());
        dto.setConcentration(row.getConcentration());
        return dto;
    }

    private ResponseEntity<?> badRequest(String message) {
        return ResponseEntity.badRequest().body(Map.of("message", message));
    }

    private ResponseEntity<?> forbidden(String message) {
        return ResponseEntity.status(HttpStatus.FORBIDDEN).body(Map.of("message", message));
    }
}
