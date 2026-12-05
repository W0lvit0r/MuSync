package org.wolvitor.CharacterSheet.services;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.wolvitor.CharacterSheet.entities.Character;
import org.wolvitor.CharacterSheet.entities.CharacterSpell;
import org.wolvitor.CharacterSheet.entities.Class;
import org.wolvitor.CharacterSheet.repos.CharacterRepository;
import org.wolvitor.CharacterSheet.repos.CharacterSpellRepository;
import org.wolvitor.Inventory.repos.InventoryItemRepository;
import org.wolvitor.Inventory.services.CharacterInventoryService;
import org.wolvitor.Spells.entities.Spell;
import org.wolvitor.Spells.repos.SpellRepository;
import org.wolvitor.common.entitites.Campaign;
import org.wolvitor.common.entitites.User;
import org.wolvitor.common.repos.CampaignRepository;
import org.wolvitor.common.repos.CatalogItemRepository;
import org.wolvitor.common.repos.UserRepository;
import org.wolvitor.dtos.CharacterSheet.CharacterSpellDTO;
import org.wolvitor.dtos.CharacterSheet.CharacterSpellRequestDTO;
import org.wolvitor.dtos.CharacterSheet.CharacterSpellUpdateRequestDTO;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.BiFunction;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

// spells-views D1: a character's spells are readable and writable by its
// owner OR the campaign's DM -- and by nobody else. The refusal tests below
// are the point of this class: widening "owner" to "owner or DM" is easy to
// overshoot into "any campaign member" (CampaignAuthUtils.isMember), and no
// happy-path test notices. So every route is refused, individually, for
//   - a campaign member who is neither owner nor DM, and
//   - a CO-OWNER who is not the campaign's owner (not a DM under
//     CampaignAuthUtils.isDungeonMaster -- non-obvious, hence pinned).
// Every refused user IS in the campaign's `users` list, so a membership
// check would admit them.
//
// CharacterInventoryService is the real one over mocked repositories: the
// guard under test is the real CharacterAccess.isOwner/isDm.
@ExtendWith(MockitoExtension.class)
class CharacterSpellAccessTest {

    private static final long CAMPAIGN_ID = 1L;
    private static final long CHARACTER_ID = 7L;
    private static final long SPELL_ID = 2L;
    private static final long CLASS_ID = 30L;
    private static final long OWNER_ID = 5L;
    private static final long DM_ID = 99L;
    private static final long OTHER_PLAYER_ID = 6L;
    private static final long CO_OWNER_ID = 8L;

    private static final String VIEW_REFUSAL =
            "only the character's owner or the campaign's DM can view this character's spells";
    private static final String CHANGE_REFUSAL =
            "only the character's owner or the campaign's DM can change this character's spells";

    @Mock
    private InventoryItemRepository inventoryItemRepository;
    @Mock
    private CatalogItemRepository catalogItemRepository;
    @Mock
    private CampaignRepository campaignRepository;
    @Mock
    private CharacterRepository characterRepository;
    @Mock
    private UserRepository userRepository;
    @Mock
    private SpellRepository spellRepository;
    @Mock
    private CharacterSpellRepository characterSpellRepository;

    private final Class wizard = classEntry();

    private CharacterSpellService service() {
        return new CharacterSpellService(new CharacterInventoryService(inventoryItemRepository,
                catalogItemRepository, campaignRepository, characterRepository, userRepository),
                spellRepository, characterSpellRepository);
    }

    // --- the five routes -------------------------------------------------

    // One of CharacterSpellService's five routes, called as `userId`.
    // `write` says which character lookup it takes: the write routes lock
    // the row (findByIdForUpdate), the read does not.
    private record Route(String name, boolean write, String refusal,
                         BiFunction<CharacterSpellService, Long, ResponseEntity<?>> call) {
        @Override
        public String toString() {
            return name;
        }
    }

    static Stream<Route> routes() {
        return Stream.of(
                new Route("list", false, VIEW_REFUSAL,
                        (service, userId) -> service.listCharacterSpells(CAMPAIGN_ID, CHARACTER_ID, userId)),
                new Route("add", true, CHANGE_REFUSAL,
                        (service, userId) -> service.addCharacterSpell(CAMPAIGN_ID, CHARACTER_ID, userId,
                                new CharacterSpellRequestDTO(SPELL_ID, true, true))),
                new Route("update", true, CHANGE_REFUSAL,
                        (service, userId) -> service.updateCharacterSpell(CAMPAIGN_ID, CHARACTER_ID, SPELL_ID,
                                userId, new CharacterSpellUpdateRequestDTO(null, false, null))),
                new Route("prepare", true, CHANGE_REFUSAL,
                        (service, userId) -> service.prepareCharacterSpell(CAMPAIGN_ID, CHARACTER_ID, SPELL_ID,
                                userId, CLASS_ID)),
                new Route("remove", true, CHANGE_REFUSAL,
                        (service, userId) -> service.removeCharacterSpell(CAMPAIGN_ID, CHARACTER_ID, SPELL_ID,
                                userId, null)));
    }

    static Stream<Arguments> refusedUsers() {
        return routes().flatMap(route -> Stream.of(
                Arguments.of(route, "a member who is neither owner nor DM", OTHER_PLAYER_ID),
                Arguments.of(route, "a co-owner who is not the campaign owner", CO_OWNER_ID)));
    }

    // --- refusals: the tests that matter ---------------------------------

    @ParameterizedTest(name = "{0}: {1} is refused")
    @MethodSource("refusedUsers")
    void everyRouteRefusesAnyoneButTheOwnerAndTheDm(Route route, String who, long userId) {
        givenCampaignAndCharacter(route.write());

        ResponseEntity<?> response = route.call().apply(service(), userId);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
        assertThat(response.getBody()).isEqualTo(Map.of("message", route.refusal()));
        // Refused before anything about the spells was read or written.
        verifyNoInteractions(spellRepository, characterSpellRepository);
    }

    // --- the DM is admitted, on every route ------------------------------

    @Test
    void theDmCanListTheCharactersSpellsAndSeesTheTrail() {
        Character character = givenCampaignAndCharacter(false);
        CharacterSpell row = new CharacterSpell(10L, character, fireBolt(), true, true);
        Instant at = Instant.parse("2026-09-21T18:30:00Z");
        row.setLastModifiedBy(DM_ID);
        row.setLastModifiedAt(at);
        when(characterSpellRepository.findByCharacter_Id(CHARACTER_ID)).thenReturn(List.of(row));

        ResponseEntity<?> response = service().listCharacterSpells(CAMPAIGN_ID, CHARACTER_ID, DM_ID);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        @SuppressWarnings("unchecked")
        List<CharacterSpellDTO> body = (List<CharacterSpellDTO>) response.getBody();
        assertThat(body).singleElement().satisfies(dto -> {
            assertThat(dto.getLastModifiedBy()).isEqualTo(DM_ID);
            assertThat(dto.getLastModifiedAt()).isEqualTo(at);
        });
    }

    @Test
    void theOwnerCanStillListTheCharactersSpells() {
        givenCampaignAndCharacter(false);
        when(characterSpellRepository.findByCharacter_Id(CHARACTER_ID)).thenReturn(List.of());

        assertThat(service().listCharacterSpells(CAMPAIGN_ID, CHARACTER_ID, OWNER_ID).getStatusCode())
                .isEqualTo(HttpStatus.OK);
    }

    @Test
    void theDmCanAddASpellAndTheRowRecordsTheDm() {
        givenCampaignAndCharacter(true);
        when(spellRepository.findById(SPELL_ID)).thenReturn(Optional.of(fireBolt()));
        when(characterSpellRepository.existsByCharacter_IdAndSpell_Id(CHARACTER_ID, SPELL_ID)).thenReturn(false);
        when(characterSpellRepository.save(any())).thenAnswer(invocation -> invocation.getArgument(0));

        Instant before = Instant.now();
        ResponseEntity<?> response = service().addCharacterSpell(CAMPAIGN_ID, CHARACTER_ID, DM_ID,
                new CharacterSpellRequestDTO(SPELL_ID, true, true));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        CharacterSpell saved = savedRow();
        assertTrail(saved, DM_ID, before);
        CharacterSpellDTO body = (CharacterSpellDTO) response.getBody();
        assertThat(body.getLastModifiedBy()).isEqualTo(DM_ID);
        assertThat(body.getLastModifiedAt()).isEqualTo(saved.getLastModifiedAt());
    }

    @Test
    void theDmCanUnprepareASpellAndTheRowRecordsTheDm() {
        Character character = givenCampaignAndCharacter(true);
        CharacterSpell existing = new CharacterSpell(10L, character, fireBolt(), true, true);
        existing.setLastModifiedBy(OWNER_ID);
        existing.setLastModifiedAt(Instant.parse("2026-01-01T00:00:00Z"));
        when(characterSpellRepository.findAllByCharacter_IdAndSpell_Id(CHARACTER_ID, SPELL_ID))
                .thenReturn(List.of(existing));
        when(characterSpellRepository.save(any())).thenAnswer(invocation -> invocation.getArgument(0));

        Instant before = Instant.now();
        ResponseEntity<?> response = service().updateCharacterSpell(CAMPAIGN_ID, CHARACTER_ID, SPELL_ID, DM_ID,
                new CharacterSpellUpdateRequestDTO(null, false, null));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(existing.isPrepared()).isFalse();
        assertTrail(existing, DM_ID, before);
        assertThat(((CharacterSpellDTO) response.getBody()).getLastModifiedBy()).isEqualTo(DM_ID);
    }

    @Test
    void theDmCanPrepareASpellAndTheNewRowRecordsTheDm() {
        givenCampaignAndCharacter(true);
        when(spellRepository.findById(SPELL_ID)).thenReturn(Optional.of(fireBolt()));
        when(characterSpellRepository.findByCharacter_IdAndSpell_IdAndCharacterClass_Id(CHARACTER_ID, SPELL_ID,
                CLASS_ID)).thenReturn(Optional.empty());
        when(characterSpellRepository.save(any())).thenAnswer(invocation -> invocation.getArgument(0));

        Instant before = Instant.now();
        ResponseEntity<?> response = service().prepareCharacterSpell(CAMPAIGN_ID, CHARACTER_ID, SPELL_ID, DM_ID,
                CLASS_ID);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        assertTrail(savedRow(), DM_ID, before);
    }

    @Test
    void theDmCanRemoveASpell() {
        Character character = givenCampaignAndCharacter(true);
        CharacterSpell existing = new CharacterSpell(10L, character, fireBolt(), true, true);
        when(characterSpellRepository.findAllByCharacter_IdAndSpell_Id(CHARACTER_ID, SPELL_ID))
                .thenReturn(List.of(existing));

        ResponseEntity<?> response = service().removeCharacterSpell(CAMPAIGN_ID, CHARACTER_ID, SPELL_ID, DM_ID, null);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        verify(characterSpellRepository).delete(existing);
    }

    // --- the trail records whoever acted, owner included -----------------

    @Test
    void theOwnersOwnChangeRecordsTheOwner() {
        Character character = givenCampaignAndCharacter(true);
        CharacterSpell existing = new CharacterSpell(10L, character, fireBolt(), false, true);
        existing.setCharacterClass(wizard);
        existing.setLastModifiedBy(DM_ID);
        existing.setLastModifiedAt(Instant.parse("2026-01-01T00:00:00Z"));
        when(spellRepository.findById(SPELL_ID)).thenReturn(Optional.of(fireBolt()));
        when(characterSpellRepository.findByCharacter_IdAndSpell_IdAndCharacterClass_Id(CHARACTER_ID, SPELL_ID,
                CLASS_ID)).thenReturn(Optional.of(existing));
        when(characterSpellRepository.save(any())).thenAnswer(invocation -> invocation.getArgument(0));

        Instant before = Instant.now();
        service().prepareCharacterSpell(CAMPAIGN_ID, CHARACTER_ID, SPELL_ID, OWNER_ID, CLASS_ID);

        // The owner re-preparing what the DM unprepared takes the trail back.
        assertTrail(existing, OWNER_ID, before);
    }

    // A no-op must not claim a change: re-preparing an already-prepared row
    // (the PUT is idempotent) or PATCHing the current values leaves the
    // previous editor on record.
    @Test
    void reapplyingTheCurrentStateLeavesTheTrailAlone() {
        Character character = givenCampaignAndCharacter(true);
        Instant earlier = Instant.parse("2026-01-01T00:00:00Z");
        CharacterSpell existing = new CharacterSpell(10L, character, fireBolt(), true, true);
        existing.setCharacterClass(wizard);
        existing.setLastModifiedBy(OWNER_ID);
        existing.setLastModifiedAt(earlier);
        when(spellRepository.findById(SPELL_ID)).thenReturn(Optional.of(fireBolt()));
        when(characterSpellRepository.findByCharacter_IdAndSpell_IdAndCharacterClass_Id(CHARACTER_ID, SPELL_ID,
                CLASS_ID)).thenReturn(Optional.of(existing));
        when(characterSpellRepository.findAllByCharacter_IdAndSpell_Id(CHARACTER_ID, SPELL_ID))
                .thenReturn(List.of(existing));
        when(characterSpellRepository.save(any())).thenAnswer(invocation -> invocation.getArgument(0));

        service().prepareCharacterSpell(CAMPAIGN_ID, CHARACTER_ID, SPELL_ID, DM_ID, CLASS_ID);
        service().updateCharacterSpell(CAMPAIGN_ID, CHARACTER_ID, SPELL_ID, DM_ID,
                new CharacterSpellUpdateRequestDTO(true, true, null));

        assertThat(existing.getLastModifiedBy()).isEqualTo(OWNER_ID);
        assertThat(existing.getLastModifiedAt()).isEqualTo(earlier);
    }

    // The DM of the campaign in the URL, against a character that belongs
    // to a DIFFERENT campaign: 404, and nothing about spells is touched.
    // Only the campaign filter in CharacterInventoryService.findCharacter
    // stands between campaign A's DM and campaign B's characters (A's id in
    // the path, B's character id); a guard reordered to admit the DM before
    // or apart from that filter would pass every other test here.
    @Test
    void theUrlCampaignsDmCannotPrepareASpellForACharacterOfAnotherCampaign() {
        givenCampaignAndCharacter(true).setCampaignId(CAMPAIGN_ID + 1);

        ResponseEntity<?> response = service().prepareCharacterSpell(CAMPAIGN_ID, CHARACTER_ID, SPELL_ID, DM_ID,
                CLASS_ID);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
        verifyNoInteractions(spellRepository, characterSpellRepository);
    }

    // task-4-brief.md test 7: the new ambiguity check (findAllByCharacter_
    // IdAndSpell_Id, added for the PATCH/DELETE classId fix) is itself a
    // spell-row lookup, so it must run AFTER the owner-or-DM guard, not
    // before or instead of it. Proven here by rigging the ambiguity check to
    // find two rows -- if the guard were reordered after it, a stranger
    // would see a 400 ("held through more than one class") instead of a
    // 403, leaking that the character holds this spell twice. The
    // verifyNoInteractions below additionally proves characterSpellRepository
    // was never even touched: the guard short-circuits before any lookup.
    @Test
    void aStrangerOnASpellHeldThroughTwoClassesGetsForbiddenNotAmbiguous() {
        givenCampaignAndCharacter(true);
        CharacterSpell viaWizard = new CharacterSpell(10L, null, fireBolt(), true, true);
        CharacterSpell viaCleric = new CharacterSpell(11L, null, fireBolt(), true, true);
        lenient().when(characterSpellRepository.findAllByCharacter_IdAndSpell_Id(CHARACTER_ID, SPELL_ID))
                .thenReturn(List.of(viaWizard, viaCleric));

        ResponseEntity<?> patchResponse = service().updateCharacterSpell(CAMPAIGN_ID, CHARACTER_ID, SPELL_ID,
                OTHER_PLAYER_ID, new CharacterSpellUpdateRequestDTO(null, false, null));
        ResponseEntity<?> deleteResponse = service().removeCharacterSpell(CAMPAIGN_ID, CHARACTER_ID, SPELL_ID,
                OTHER_PLAYER_ID, null);

        assertThat(patchResponse.getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
        assertThat(patchResponse.getBody()).isEqualTo(Map.of("message", CHANGE_REFUSAL));
        assertThat(deleteResponse.getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
        assertThat(deleteResponse.getBody()).isEqualTo(Map.of("message", CHANGE_REFUSAL));
        verifyNoInteractions(spellRepository, characterSpellRepository);
    }

    @Test
    void anUnknownCampaignIsNotFoundBeforeAnyGuard() {
        when(campaignRepository.findById(CAMPAIGN_ID)).thenReturn(Optional.empty());

        assertThat(service().removeCharacterSpell(CAMPAIGN_ID, CHARACTER_ID, SPELL_ID, DM_ID, null).getStatusCode())
                .isEqualTo(HttpStatus.NOT_FOUND);
        verify(characterSpellRepository, never()).delete(any());
    }

    // --- fixtures --------------------------------------------------------

    // DM_ID owns the campaign. OTHER_PLAYER_ID and CO_OWNER_ID are both
    // members, and CO_OWNER_ID is a co-owner besides.
    private Character givenCampaignAndCharacter(boolean write) {
        User dm = user(DM_ID, "DM");
        User owner = user(OWNER_ID, "Owner");
        User otherPlayer = user(OTHER_PLAYER_ID, "Other");
        User coOwner = user(CO_OWNER_ID, "CoOwner");
        when(campaignRepository.findById(CAMPAIGN_ID)).thenReturn(Optional.of(new Campaign(CAMPAIGN_ID,
                "Test Campaign", "code", List.of(dm, owner, otherPlayer, coOwner), dm, List.of(coOwner), null)));

        Character character = new Character();
        character.setId(CHARACTER_ID);
        character.setCampaignId(CAMPAIGN_ID);
        character.setOwnerId(OWNER_ID);
        character.setClasses(List.of(wizard));
        if (write) {
            when(characterRepository.findByIdForUpdate(CHARACTER_ID)).thenReturn(Optional.of(character));
        } else {
            when(characterRepository.findById(CHARACTER_ID)).thenReturn(Optional.of(character));
        }
        return character;
    }

    private static User user(long id, String name) {
        return new User(id, name, name + "@example.invalid", null, null, true, null, null);
    }

    private static Class classEntry() {
        Class entry = new Class();
        entry.setId(CLASS_ID);
        entry.setName("Wizard");
        return entry;
    }

    private static Spell fireBolt() {
        Spell spell = new Spell();
        spell.setId(SPELL_ID);
        spell.setName("Fire Bolt");
        return spell;
    }

    private CharacterSpell savedRow() {
        ArgumentCaptor<CharacterSpell> captor = ArgumentCaptor.forClass(CharacterSpell.class);
        verify(characterSpellRepository).save(captor.capture());
        return captor.getValue();
    }

    // Plain Instant.now() in the service, so assert a sane window rather
    // than an exact instant.
    private static void assertTrail(CharacterSpell row, long expectedEditor, Instant before) {
        assertThat(row.getLastModifiedBy()).isEqualTo(expectedEditor);
        assertThat(row.getLastModifiedAt()).isNotNull()
                .isBetween(before, Instant.now());
    }
}
