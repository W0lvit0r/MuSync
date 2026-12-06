package org.wolvitor.CharacterSheet.pdfimport;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.wolvitor.CharacterSheet.entities.Character;
import org.wolvitor.Classes.entities.Species;
import org.wolvitor.Classes.services.SpeciesCatalog;
import org.wolvitor.Classes.services.SpeciesLinker;

import java.util.Optional;

// Species D14: links the imported RACE text to a leaf species the campaign
// can see, on an exact trimmed, case-insensitive name. Runs after
// IdentityAbilitiesImporter, which sets RACE, the size and the scores the
// linker's D10/D11 read.
@Component
@RequiredArgsConstructor
public class SpeciesImportLinker {

    private final SpeciesCatalog catalog;
    private final SpeciesLinker linker;

    public void apply(Character character) {
        String race = character.getSpecies();
        if (race == null || race.isBlank() || character.getCampaignId() == null) {
            return;
        }
        Optional<Species> match = catalog.findVisibleByName(character.getCampaignId(), race);
        if (match.isEmpty()) {
            ManualReviewNotes.flag(character, "Species '" + race.trim() + "' not found");
            return;
        }
        if (!SpeciesCatalog.isLeaf(match.get())) {
            ManualReviewNotes.flag(character,
                    "Species '" + match.get().getName() + "' is a parent species; link a subspecies");
            return;
        }
        linker.link(character, match.get());
    }
}
