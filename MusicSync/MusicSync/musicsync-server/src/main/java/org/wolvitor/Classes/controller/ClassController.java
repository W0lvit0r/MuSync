package org.wolvitor.Classes.controller;

import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.wolvitor.Classes.services.ClassManagementService;
import org.wolvitor.dtos.Classes.ActionRequestDTO;
import org.wolvitor.dtos.Classes.ClassCopyRequestDTO;
import org.wolvitor.dtos.Classes.ClassReplacesRequestDTO;
import org.wolvitor.dtos.Classes.ClassRequestDTO;
import org.wolvitor.dtos.Classes.ClassSpellBudgetsRequestDTO;
import org.wolvitor.dtos.Classes.EffectRequestDTO;
import org.wolvitor.dtos.Classes.FeatureRequestDTO;
import org.wolvitor.dtos.Classes.OptionRequestDTO;
import org.wolvitor.dtos.Classes.PassiveRequestDTO;
import org.wolvitor.dtos.Classes.UpdateClassRequestDTO;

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

    // Named updateClass, not renameClass: the request body also carries
    // casterProgression now, not just name.
    @PutMapping("/{campaignId}/classes/{classId}")
    public ResponseEntity<?> updateClass(
            @PathVariable("campaignId") Long campaignId,
            @PathVariable("classId") Long classId,
            @RequestParam("userId") Long userId,
            @RequestBody UpdateClassRequestDTO request) {
        return classManagementService.updateClass(campaignId, userId, classId, request);
    }

    @PutMapping("/{campaignId}/classes/{classId}/budgets")
    public ResponseEntity<?> setBudgets(
            @PathVariable("campaignId") Long campaignId,
            @PathVariable("classId") Long classId,
            @RequestParam("userId") Long userId,
            @RequestBody ClassSpellBudgetsRequestDTO request) {
        return classManagementService.setBudgets(campaignId, userId, classId, request);
    }

    @PutMapping("/{campaignId}/classes/{classId}/replaces")
    public ResponseEntity<?> setReplaces(
            @PathVariable("campaignId") Long campaignId,
            @PathVariable("classId") Long classId,
            @RequestParam("userId") Long userId,
            @RequestBody ClassReplacesRequestDTO request) {
        return classManagementService.setReplaces(campaignId, userId, classId, request);
    }

    // Deep-copies a global class into the campaign as homebrew (Task 6).
    // The body is optional: without a name the copy is "<Name> (Homebrew)".
    @PostMapping("/{campaignId}/classes/{classId}/copy")
    public ResponseEntity<?> copyClass(
            @PathVariable("campaignId") Long campaignId,
            @PathVariable("classId") Long classId,
            @RequestParam("userId") Long userId,
            @RequestBody(required = false) ClassCopyRequestDTO request) {
        return classManagementService.copyClass(campaignId, userId, classId, request);
    }

    @DeleteMapping("/{campaignId}/classes/{classId}")
    public ResponseEntity<?> deleteClass(
            @PathVariable("campaignId") Long campaignId,
            @PathVariable("classId") Long classId,
            @RequestParam("userId") Long userId) {
        return classManagementService.deleteClass(campaignId, userId, classId);
    }

    @PostMapping("/{campaignId}/classes/{classId}/features")
    public ResponseEntity<?> addFeature(
            @PathVariable("campaignId") Long campaignId,
            @PathVariable("classId") Long classId,
            @RequestParam("userId") Long userId,
            @RequestBody FeatureRequestDTO request) {
        return classManagementService.addFeature(campaignId, userId, classId, request);
    }

    @PutMapping("/{campaignId}/classes/{classId}/features/{featureId}")
    public ResponseEntity<?> editFeature(
            @PathVariable("campaignId") Long campaignId,
            @PathVariable("classId") Long classId,
            @PathVariable("featureId") Long featureId,
            @RequestParam("userId") Long userId,
            @RequestBody FeatureRequestDTO request) {
        return classManagementService.editFeature(campaignId, userId, classId, featureId, request);
    }

    @DeleteMapping("/{campaignId}/classes/{classId}/features/{featureId}")
    public ResponseEntity<?> removeFeature(
            @PathVariable("campaignId") Long campaignId,
            @PathVariable("classId") Long classId,
            @PathVariable("featureId") Long featureId,
            @RequestParam("userId") Long userId) {
        return classManagementService.removeFeature(campaignId, userId, classId, featureId);
    }

    @PostMapping("/{campaignId}/classes/{classId}/features/{choiceId}/options")
    public ResponseEntity<?> addOption(
            @PathVariable("campaignId") Long campaignId,
            @PathVariable("classId") Long classId,
            @PathVariable("choiceId") Long choiceId,
            @RequestParam("userId") Long userId,
            @RequestBody OptionRequestDTO request) {
        return classManagementService.addOption(campaignId, userId, classId, choiceId, request);
    }

    @PostMapping("/{campaignId}/classes/{classId}/features/{featureId}/actions")
    public ResponseEntity<?> addAction(
            @PathVariable("campaignId") Long campaignId,
            @PathVariable("classId") Long classId,
            @PathVariable("featureId") Long featureId,
            @RequestParam("userId") Long userId,
            @RequestBody ActionRequestDTO request) {
        return classManagementService.addAction(campaignId, userId, classId, featureId, request);
    }

    @PutMapping("/{campaignId}/classes/{classId}/features/{featureId}/actions/{actionId}")
    public ResponseEntity<?> editAction(
            @PathVariable("campaignId") Long campaignId,
            @PathVariable("classId") Long classId,
            @PathVariable("featureId") Long featureId,
            @PathVariable("actionId") Long actionId,
            @RequestParam("userId") Long userId,
            @RequestBody ActionRequestDTO request) {
        return classManagementService.editAction(campaignId, userId, classId, featureId, actionId, request);
    }

    @DeleteMapping("/{campaignId}/classes/{classId}/features/{featureId}/actions/{actionId}")
    public ResponseEntity<?> removeAction(
            @PathVariable("campaignId") Long campaignId,
            @PathVariable("classId") Long classId,
            @PathVariable("featureId") Long featureId,
            @PathVariable("actionId") Long actionId,
            @RequestParam("userId") Long userId) {
        return classManagementService.removeAction(campaignId, userId, classId, featureId, actionId);
    }

    @PostMapping("/{campaignId}/classes/{classId}/features/{featureId}/passives")
    public ResponseEntity<?> addPassive(
            @PathVariable("campaignId") Long campaignId,
            @PathVariable("classId") Long classId,
            @PathVariable("featureId") Long featureId,
            @RequestParam("userId") Long userId,
            @RequestBody PassiveRequestDTO request) {
        return classManagementService.addPassive(campaignId, userId, classId, featureId, request);
    }

    @PutMapping("/{campaignId}/classes/{classId}/features/{featureId}/passives/{passiveId}")
    public ResponseEntity<?> editPassive(
            @PathVariable("campaignId") Long campaignId,
            @PathVariable("classId") Long classId,
            @PathVariable("featureId") Long featureId,
            @PathVariable("passiveId") Long passiveId,
            @RequestParam("userId") Long userId,
            @RequestBody PassiveRequestDTO request) {
        return classManagementService.editPassive(campaignId, userId, classId, featureId, passiveId, request);
    }

    @DeleteMapping("/{campaignId}/classes/{classId}/features/{featureId}/passives/{passiveId}")
    public ResponseEntity<?> removePassive(
            @PathVariable("campaignId") Long campaignId,
            @PathVariable("classId") Long classId,
            @PathVariable("featureId") Long featureId,
            @PathVariable("passiveId") Long passiveId,
            @RequestParam("userId") Long userId) {
        return classManagementService.removePassive(campaignId, userId, classId, featureId, passiveId);
    }

    @PostMapping("/{campaignId}/classes/{classId}/features/{featureId}/passives/{passiveId}/effects")
    public ResponseEntity<?> addEffect(
            @PathVariable("campaignId") Long campaignId,
            @PathVariable("classId") Long classId,
            @PathVariable("featureId") Long featureId,
            @PathVariable("passiveId") Long passiveId,
            @RequestParam("userId") Long userId,
            @RequestBody EffectRequestDTO request) {
        return classManagementService.addEffect(campaignId, userId, classId, featureId, passiveId, request);
    }

    @PutMapping("/{campaignId}/classes/{classId}/features/{featureId}/passives/{passiveId}/effects/{effectType}/{effectId}")
    public ResponseEntity<?> editEffect(
            @PathVariable("campaignId") Long campaignId,
            @PathVariable("classId") Long classId,
            @PathVariable("featureId") Long featureId,
            @PathVariable("passiveId") Long passiveId,
            @PathVariable("effectType") String effectType,
            @PathVariable("effectId") Long effectId,
            @RequestParam("userId") Long userId,
            @RequestBody EffectRequestDTO request) {
        return classManagementService.editEffect(campaignId, userId, classId, featureId, passiveId, effectType, effectId, request);
    }

    @DeleteMapping("/{campaignId}/classes/{classId}/features/{featureId}/passives/{passiveId}/effects/{effectType}/{effectId}")
    public ResponseEntity<?> removeEffect(
            @PathVariable("campaignId") Long campaignId,
            @PathVariable("classId") Long classId,
            @PathVariable("featureId") Long featureId,
            @PathVariable("passiveId") Long passiveId,
            @PathVariable("effectType") String effectType,
            @PathVariable("effectId") Long effectId,
            @RequestParam("userId") Long userId) {
        return classManagementService.removeEffect(campaignId, userId, classId, featureId, passiveId, effectType, effectId);
    }
}
