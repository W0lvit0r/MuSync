package org.wolvitor.CharacterSheet.services;

import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.wolvitor.Inventory.services.CharacterInventoryService;
import org.wolvitor.Inventory.services.CharacterInventoryService.CharacterAccess;

// The route half of the spellbook read: the guard, and nothing else.
// SpellbookAssembler does the assembly.
//
// Who may read it: the character's owner OR the campaign's DM (spells-views
// D1, decided 2026-09-21). This is a settled rule, not an open question, and
// it is the same rule everywhere a character's spells are touched --
// CharacterSpellService's read and write routes use the identical
// CharacterAccess check, as does CharacterConditionService. The DM reads AND
// writes: a spellbook the DM could read but not fix would reproduce the
// split D1 exists to close, so do not "restore consistency" by narrowing
// this back to owner-only in one place.
//
// "DM" is CampaignAuthUtils.isDungeonMaster -- the campaign's owner. A
// co-owner is not a DM, and an ordinary campaign member is neither; both are
// refused. Never widen this to CampaignAuthUtils.isMember.
//
// Because a player's spellbook can now change without the player acting,
// the assembler marks every entry whose row was last changed by someone
// other than the character's owner (SpellbookEntryDTO.changedByNonOwner).
@Service
@RequiredArgsConstructor
public class SpellbookService {

    static final String FORBIDDEN =
            "only the character's owner or the campaign's DM can view this character's spellbook";

    private final CharacterInventoryService characterInventoryService;
    private final SpellbookAssembler assembler;

    // Read-only transaction so the assembler's lazy associations resolve
    // inside one persistence context rather than one per repository call.
    @Transactional(readOnly = true)
    public ResponseEntity<?> getSpellbook(Long campaignId, Long characterId, Long userId) {
        Object accessOrError = characterInventoryService.findCharacter(campaignId, characterId);
        if (accessOrError instanceof ResponseEntity<?> error) {
            return error;
        }
        CharacterAccess access = (CharacterAccess) accessOrError;
        if (!access.isOwner(userId) && !access.isDm(userId)) {
            return CharacterInventoryService.forbidden(FORBIDDEN);
        }
        // The campaign's owner -- the DM -- is the only editor the trail
        // names, and Campaign.owner is an eager @ManyToOne, already loaded
        // with the campaign above. Campaign.users is lazy and deliberately
        // not passed: resolving names from it would cost a query.
        return ResponseEntity.ok(assembler.assemble(access.character(), access.campaign().getOwner()));
    }
}
