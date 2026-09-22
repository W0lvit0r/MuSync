package org.wolvitor.Classes.controller;

import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.wolvitor.Classes.services.SpeciesEntryService;
import org.wolvitor.dtos.Species.SpeciesEntryRequestDTO;

@RestController
@RequestMapping("api")
@RequiredArgsConstructor
public class SpeciesEntryController {

    private final SpeciesEntryService speciesEntryService;

    @GetMapping("/{campaignId}/species-entries")
    public ResponseEntity<?> list(@PathVariable("campaignId") Long campaignId,
                                  @RequestParam("userId") Long userId) {
        return speciesEntryService.list(campaignId, userId);
    }

    @PutMapping("/{campaignId}/species-entries/{characterId}")
    public ResponseEntity<?> assign(@PathVariable("campaignId") Long campaignId,
                                    @PathVariable("characterId") Long characterId,
                                    @RequestParam("userId") Long userId,
                                    @RequestBody SpeciesEntryRequestDTO request) {
        return speciesEntryService.assign(campaignId, userId, characterId, request);
    }
}
