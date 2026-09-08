package org.wolvitor.Notes.controller;

import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import org.wolvitor.Notes.services.NotePageService;
import org.wolvitor.dtos.Notes.CreateNotePageRequestDTO;
import org.wolvitor.dtos.Notes.MoveNotePageRequestDTO;
import org.wolvitor.dtos.Notes.SetNoteVisibilityRequestDTO;
import org.wolvitor.dtos.Notes.UpdateNotePageRequestDTO;

@RestController
@RequestMapping("api")
@RequiredArgsConstructor
public class NotePageController {

    private final NotePageService notePageService;

    @GetMapping("/{campaignId}/notes")
    public ResponseEntity<?> getTree(
            @PathVariable("campaignId") Long campaignId,
            @RequestParam("userId") Long userId,
            @RequestParam("scope") String scope) {
        return notePageService.getTree(campaignId, userId, scope);
    }

    @PostMapping("/{campaignId}/notes")
    public ResponseEntity<?> createPage(
            @PathVariable("campaignId") Long campaignId,
            @RequestParam("userId") Long userId,
            @RequestBody CreateNotePageRequestDTO request) {
        return notePageService.createPage(campaignId, userId, request);
    }

    @PutMapping("/{campaignId}/notes/{pageId}")
    public ResponseEntity<?> updatePage(
            @PathVariable("campaignId") Long campaignId,
            @PathVariable("pageId") Long pageId,
            @RequestParam("userId") Long userId,
            @RequestBody UpdateNotePageRequestDTO request) {
        return notePageService.updatePage(campaignId, userId, pageId, request);
    }

    @PutMapping("/{campaignId}/notes/{pageId}/move")
    public ResponseEntity<?> movePage(
            @PathVariable("campaignId") Long campaignId,
            @PathVariable("pageId") Long pageId,
            @RequestParam("userId") Long userId,
            @RequestBody MoveNotePageRequestDTO request) {
        return notePageService.movePage(campaignId, userId, pageId, request);
    }

    @PutMapping("/{campaignId}/notes/{pageId}/visibility")
    public ResponseEntity<?> setVisibility(
            @PathVariable("campaignId") Long campaignId,
            @PathVariable("pageId") Long pageId,
            @RequestParam("userId") Long userId,
            @RequestBody SetNoteVisibilityRequestDTO request) {
        return notePageService.setVisibility(campaignId, userId, pageId, request);
    }

    @DeleteMapping("/{campaignId}/notes/{pageId}")
    public ResponseEntity<?> deletePage(
            @PathVariable("campaignId") Long campaignId,
            @PathVariable("pageId") Long pageId,
            @RequestParam("userId") Long userId) {
        return notePageService.deletePage(campaignId, userId, pageId);
    }

    @PostMapping("/{campaignId}/notes/{pageId}/images")
    public ResponseEntity<?> uploadImage(
            @PathVariable("campaignId") Long campaignId,
            @PathVariable("pageId") Long pageId,
            @RequestParam("userId") Long userId,
            @RequestParam("file") MultipartFile file) {
        return notePageService.uploadImage(campaignId, userId, pageId, file);
    }
}
