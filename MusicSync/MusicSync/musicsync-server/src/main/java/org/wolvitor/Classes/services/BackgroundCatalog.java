package org.wolvitor.Classes.services;

import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Component;
import org.wolvitor.Classes.entities.Background;
import org.wolvitor.Classes.repos.BackgroundRepository;
import org.wolvitor.Classes.utils.ClassNames;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

// The background rules every consumer shares: what a campaign can see and the
// name rule (as FeatCatalog).
@Component
@RequiredArgsConstructor
public class BackgroundCatalog {

    private final BackgroundRepository backgroundRepository;

    // Globals first, then the campaign's homebrew backgrounds, each in id order.
    public List<Background> visible(Long campaignId) {
        List<Background> all = new ArrayList<>(backgroundRepository.findByCampaignIdIsNullOrderByIdAsc());
        if (campaignId != null) {
            all.addAll(backgroundRepository.findByCampaignIdOrderByIdAsc(campaignId));
        }
        return all;
    }

    // A null campaignId sees globals only.
    public Optional<Background> findVisible(Long campaignId, Long backgroundId) {
        return backgroundRepository.findById(backgroundId)
                .filter(b -> b.isGlobal() || Objects.equals(campaignId, b.getCampaignId()));
    }

    public Optional<Background> findWritable(Long campaignId, Long backgroundId) {
        return backgroundRepository.findById(backgroundId)
                .filter(b -> !b.isGlobal() && b.getCampaignId().equals(campaignId));
    }

    // Unique across the globals and this campaign's backgrounds. ownId is
    // excluded (a rename keeping its name).
    public Optional<ResponseEntity<?>> nameProblem(Long campaignId, String name, Long ownId) {
        String normalized = ClassNames.normalize(name);
        Optional<Background> clash = visible(campaignId).stream()
                .filter(b -> !b.getId().equals(ownId))
                .filter(b -> ClassNames.normalize(b.getName()).equals(normalized))
                .findFirst();
        if (clash.isEmpty()) {
            return Optional.empty();
        }
        String message = clash.get().isGlobal()
                ? clash.get().getName() + " is an SRD background; use a different name, e.g. '"
                        + clash.get().getName() + " (Homebrew)'"
                : "a background named '" + name.trim() + "' already exists in this campaign";
        return Optional.of(ResponseEntity.status(HttpStatus.CONFLICT).body(Map.of("message", message)));
    }
}
