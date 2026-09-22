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
import org.wolvitor.Classes.services.SubclassService;
import org.wolvitor.dtos.Classes.SubclassRequestDTO;

@RestController
@RequestMapping("api")
@RequiredArgsConstructor
public class SubclassController {

    private final SubclassService subclassService;

    @GetMapping("/{campaignId}/subclasses")
    public ResponseEntity<?> listGroups(
            @PathVariable("campaignId") Long campaignId,
            @RequestParam("userId") Long userId) {
        return subclassService.listGroups(campaignId, userId);
    }

    @GetMapping("/{campaignId}/subclasses/{subclassId}")
    public ResponseEntity<?> getSubclass(
            @PathVariable("campaignId") Long campaignId,
            @PathVariable("subclassId") Long subclassId,
            @RequestParam("userId") Long userId) {
        return subclassService.getSubclass(campaignId, userId, subclassId);
    }

    @PostMapping("/{campaignId}/subclasses")
    public ResponseEntity<?> createSubclass(
            @PathVariable("campaignId") Long campaignId,
            @RequestParam("userId") Long userId,
            @RequestBody SubclassRequestDTO request) {
        return subclassService.createSubclass(campaignId, userId, request);
    }

    // Renames a subclass; the body's classId is ignored -- a subclass never
    // moves to another class (SubclassRequestDTO).
    @PutMapping("/{campaignId}/subclasses/{subclassId}")
    public ResponseEntity<?> renameSubclass(
            @PathVariable("campaignId") Long campaignId,
            @PathVariable("subclassId") Long subclassId,
            @RequestParam("userId") Long userId,
            @RequestBody SubclassRequestDTO request) {
        return subclassService.renameSubclass(campaignId, userId, subclassId, request);
    }

    @DeleteMapping("/{campaignId}/subclasses/{subclassId}")
    public ResponseEntity<?> deleteSubclass(
            @PathVariable("campaignId") Long campaignId,
            @PathVariable("subclassId") Long subclassId,
            @RequestParam("userId") Long userId) {
        return subclassService.deleteSubclass(campaignId, userId, subclassId);
    }
}
