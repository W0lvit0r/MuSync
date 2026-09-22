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
import org.wolvitor.Classes.services.ClassEntryAssignmentService;
import org.wolvitor.dtos.Classes.ClassEntryAssignmentRequestDTO;
import org.wolvitor.dtos.Classes.ClassEntrySubclassRequestDTO;

// DM-Space class-entry assignment routes (class-model-merge Task 5),
// separate from ClassController: these operate on character_classes rows
// (a character's class entries), not on classes themselves.
@RestController
@RequestMapping("api")
@RequiredArgsConstructor
public class ClassEntryController {

    private final ClassEntryAssignmentService classEntryAssignmentService;

    @GetMapping("/{campaignId}/class-entries")
    public ResponseEntity<?> list(
            @PathVariable("campaignId") Long campaignId,
            @RequestParam("userId") Long userId) {
        return classEntryAssignmentService.list(campaignId, userId);
    }

    @PutMapping("/{campaignId}/class-entries/{entryId}")
    public ResponseEntity<?> assign(
            @PathVariable("campaignId") Long campaignId,
            @PathVariable("entryId") Long entryId,
            @RequestParam("userId") Long userId,
            @RequestBody ClassEntryAssignmentRequestDTO request) {
        return classEntryAssignmentService.assign(campaignId, userId, entryId, request);
    }

    // D12, A1: the subclass link has its own route, so the class PUT above
    // keeps its {classId}-only body.
    @PutMapping("/{campaignId}/class-entries/{entryId}/subclass")
    public ResponseEntity<?> assignSubclass(
            @PathVariable("campaignId") Long campaignId,
            @PathVariable("entryId") Long entryId,
            @RequestParam("userId") Long userId,
            @RequestBody ClassEntrySubclassRequestDTO request) {
        return classEntryAssignmentService.assignSubclass(campaignId, userId, entryId, request);
    }
}
