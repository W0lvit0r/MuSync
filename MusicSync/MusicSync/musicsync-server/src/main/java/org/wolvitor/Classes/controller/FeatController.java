package org.wolvitor.Classes.controller;

import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.wolvitor.Classes.services.FeatService;
import org.wolvitor.dtos.Feats.FeatRequestDTO;

@RestController
@RequestMapping("api")
@RequiredArgsConstructor
public class FeatController {

    private final FeatService featService;

    @GetMapping("/{campaignId}/feats")
    public ResponseEntity<?> listFeats(@PathVariable("campaignId") Long campaignId,
                                       @RequestParam("userId") Long userId) {
        return featService.listFeats(campaignId, userId);
    }

    @GetMapping("/{campaignId}/feats/{featId}")
    public ResponseEntity<?> getFeat(@PathVariable("campaignId") Long campaignId,
                                     @PathVariable("featId") Long featId,
                                     @RequestParam("userId") Long userId) {
        return featService.getFeat(campaignId, userId, featId);
    }

    @PostMapping("/{campaignId}/feats")
    public ResponseEntity<?> createFeat(@PathVariable("campaignId") Long campaignId,
                                        @RequestParam("userId") Long userId,
                                        @RequestBody FeatRequestDTO request) {
        return featService.createFeat(campaignId, userId, request);
    }

    // A full replace: prerequisites and repeatable are required (D22, A7).
    @PutMapping("/{campaignId}/feats/{featId}")
    public ResponseEntity<?> updateFeat(@PathVariable("campaignId") Long campaignId,
                                        @PathVariable("featId") Long featId,
                                        @RequestParam("userId") Long userId,
                                        @RequestBody FeatRequestDTO request) {
        return featService.updateFeat(campaignId, userId, featId, request);
    }

    @DeleteMapping("/{campaignId}/feats/{featId}")
    public ResponseEntity<?> deleteFeat(@PathVariable("campaignId") Long campaignId,
                                        @PathVariable("featId") Long featId,
                                        @RequestParam("userId") Long userId) {
        return featService.deleteFeat(campaignId, userId, featId);
    }

    // The feat's feature tree: Task 3.
}
