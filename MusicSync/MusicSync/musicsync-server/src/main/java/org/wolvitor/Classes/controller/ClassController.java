package org.wolvitor.Classes.controller;

import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.wolvitor.Classes.services.ClassManagementService;
import org.wolvitor.dtos.Classes.ClassRequestDTO;

@RestController
@RequestMapping("api")
@RequiredArgsConstructor
public class ClassController {

    private final ClassManagementService classManagementService;

    @GetMapping("/{campaignId}/classes")
    public ResponseEntity<?> listClasses(
            @PathVariable("campaignId") Long campaignId,
            @RequestParam("userId") Long userId) {
        return classManagementService.listClasses(campaignId, userId);
    }

    @GetMapping("/{campaignId}/classes/{classId}")
    public ResponseEntity<?> getClass(
            @PathVariable("campaignId") Long campaignId,
            @PathVariable("classId") Long classId,
            @RequestParam("userId") Long userId) {
        return classManagementService.getClass(campaignId, userId, classId);
    }

    @PostMapping("/{campaignId}/classes")
    public ResponseEntity<?> createClass(
            @PathVariable("campaignId") Long campaignId,
            @RequestParam("userId") Long userId,
            @RequestBody ClassRequestDTO request) {
        return classManagementService.createClass(campaignId, userId, request);
    }

    @PutMapping("/{campaignId}/classes/{classId}")
    public ResponseEntity<?> renameClass(
            @PathVariable("campaignId") Long campaignId,
            @PathVariable("classId") Long classId,
            @RequestParam("userId") Long userId,
            @RequestBody ClassRequestDTO request) {
        return classManagementService.renameClass(campaignId, userId, classId, request);
    }

    @DeleteMapping("/{campaignId}/classes/{classId}")
    public ResponseEntity<?> deleteClass(
            @PathVariable("campaignId") Long campaignId,
            @PathVariable("classId") Long classId,
            @RequestParam("userId") Long userId) {
        return classManagementService.deleteClass(campaignId, userId, classId);
    }
}
