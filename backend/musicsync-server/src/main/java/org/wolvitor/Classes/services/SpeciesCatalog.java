package org.wolvitor.Classes.services;

import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Component;
import org.wolvitor.Classes.entities.Species;
import org.wolvitor.Classes.repos.SpeciesRepository;
import org.wolvitor.Classes.utils.ClassNames;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;

// The species rules every consumer shares (species D3-D5, D14): what a
// campaign can see, what counts as a leaf, and the name rule.
@Component
@RequiredArgsConstructor
public class SpeciesCatalog {

    private final SpeciesRepository speciesRepository;

    // Globals first, then the campaign's homebrew species, each in id order.
    public List<Species> visible(Long campaignId) {
        List<Species> all = new ArrayList<>(speciesRepository.findByCampaignIdIsNullOrderByIdAsc());
        all.addAll(speciesRepository.findByCampaignIdOrderByIdAsc(campaignId));
        return all;
    }

    public Optional<Species> findVisible(Long campaignId, Long speciesId) {
        return speciesRepository.findById(speciesId)
                .filter(s -> s.isGlobal() || campaignId.equals(s.getCampaignId()));
    }

    public Optional<Species> findWritable(Long campaignId, Long speciesId) {
        return speciesRepository.findById(speciesId)
                .filter(s -> campaignId.equals(s.getCampaignId()));
    }

    // D3. Campaign-independent: a global species only gets homebrew
    // subspecies when it already has global ones (D4), and a homebrew
    // species' subspecies are all of its own campaign.
    public static boolean isLeaf(Species species) {
        return species.getSubspecies() == null || species.getSubspecies().isEmpty();
    }

    // D5: unique across the globals and this campaign's homebrew species,
    // parents and leaves alike. ownId is excluded (a rename keeping its name).
    public Optional<ResponseEntity<?>> nameProblem(Long campaignId, String name, Long ownId) {
        String normalized = ClassNames.normalize(name);
        Optional<Species> clash = visible(campaignId).stream()
                .filter(s -> !s.getId().equals(ownId))
                .filter(s -> ClassNames.normalize(s.getName()).equals(normalized))
                .findFirst();
        if (clash.isEmpty()) {
            return Optional.empty();
        }
        String message = clash.get().isGlobal()
                ? clash.get().getName() + " is an SRD species; use a different name, e.g. '"
                        + clash.get().getName() + " (Homebrew)'"
                : "a species named '" + name.trim() + "' already exists in this campaign";
        return Optional.of(ResponseEntity.status(HttpStatus.CONFLICT).body(Map.of("message", message)));
    }

    // D14 / A8.
    public Optional<Species> findVisibleByName(Long campaignId, String name) {
        if (name == null || name.isBlank()) {
            return Optional.empty();
        }
        return speciesRepository.findVisibleByNormalizedName(campaignId, ClassNames.normalize(name)).stream()
                .findFirst();
    }
}
