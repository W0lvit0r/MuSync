package org.wolvitor.Classes.services;

import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Component;
import org.wolvitor.Classes.entities.Feat;
import org.wolvitor.Classes.repos.FeatRepository;
import org.wolvitor.Classes.utils.ClassNames;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

// The feat rules every consumer shares (feats D2, D9, D13): what a campaign
// can see and the name rule.
@Component
@RequiredArgsConstructor
public class FeatCatalog {

    private final FeatRepository featRepository;

    // Globals first, then the campaign's homebrew feats, each in id order.
    public List<Feat> visible(Long campaignId) {
        List<Feat> all = new ArrayList<>(featRepository.findByCampaignIdIsNullOrderByIdAsc());
        if (campaignId != null) {
            all.addAll(featRepository.findByCampaignIdOrderByIdAsc(campaignId));
        }
        return all;
    }

    // A null campaignId (a global feat's own scope) sees globals only (D9).
    public Optional<Feat> findVisible(Long campaignId, Long featId) {
        return featRepository.findById(featId)
                .filter(f -> f.isGlobal() || Objects.equals(campaignId, f.getCampaignId()));
    }

    public Optional<Feat> findWritable(Long campaignId, Long featId) {
        return featRepository.findById(featId)
                .filter(f -> !f.isGlobal() && f.getCampaignId().equals(campaignId));
    }

    // D2: unique across the globals and this campaign's feats. ownId is
    // excluded (a rename keeping its name).
    public Optional<ResponseEntity<?>> nameProblem(Long campaignId, String name, Long ownId) {
        String normalized = ClassNames.normalize(name);
        Optional<Feat> clash = visible(campaignId).stream()
                .filter(f -> !f.getId().equals(ownId))
                .filter(f -> ClassNames.normalize(f.getName()).equals(normalized))
                .findFirst();
        if (clash.isEmpty()) {
            return Optional.empty();
        }
        String message = clash.get().isGlobal()
                ? clash.get().getName() + " is an SRD feat; use a different name, e.g. '"
                        + clash.get().getName() + " (Homebrew)'"
                : "a feat named '" + name.trim() + "' already exists in this campaign";
        return Optional.of(ResponseEntity.status(HttpStatus.CONFLICT).body(Map.of("message", message)));
    }

    // D13: exact, trimmed, case-insensitive; globals win a (rule-breaking) tie.
    public Optional<Feat> findVisibleByName(Long campaignId, String name) {
        if (name == null || name.isBlank()) {
            return Optional.empty();
        }
        return featRepository.findVisibleByNormalizedName(campaignId, ClassNames.normalize(name)).stream()
                .findFirst();
    }
}
