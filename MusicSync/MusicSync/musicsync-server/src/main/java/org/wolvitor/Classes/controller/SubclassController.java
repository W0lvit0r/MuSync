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
import org.wolvitor.dtos.Classes.ActionRequestDTO;
import org.wolvitor.dtos.Classes.ClassSpellBudgetsRequestDTO;
import org.wolvitor.dtos.Classes.EffectRequestDTO;
import org.wolvitor.dtos.Classes.FeatureRequestDTO;
import org.wolvitor.dtos.Classes.OptionRequestDTO;
import org.wolvitor.dtos.Classes.PassiveRequestDTO;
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

    // Clears casterProgression back to null ("inherit from class") -- the
    // only way back, since renameSubclass treats a null casterProgression
    // in its request body as "leave it unchanged" (SubclassRequestDTO).
    @DeleteMapping("/{campaignId}/subclasses/{subclassId}/caster-progression")
    public ResponseEntity<?> clearCasterProgression(
            @PathVariable("campaignId") Long campaignId,
            @PathVariable("subclassId") Long subclassId,
            @RequestParam("userId") Long userId) {
        return subclassService.clearCasterProgression(campaignId, userId, subclassId);
    }

    // Mirrors ClassController.setBudgets, one for one, under a subclass
    // (Task 9).
    @PutMapping("/{campaignId}/subclasses/{subclassId}/budgets")
    public ResponseEntity<?> setBudgets(
            @PathVariable("campaignId") Long campaignId,
            @PathVariable("subclassId") Long subclassId,
            @RequestParam("userId") Long userId,
            @RequestBody ClassSpellBudgetsRequestDTO request) {
        return subclassService.setBudgets(campaignId, userId, subclassId, request);
    }

    // The subclass's own feature tree: ClassController's feature, option,
    // action, passive and effect routes one for one, under a subclass.

    @PostMapping("/{campaignId}/subclasses/{subclassId}/features")
    public ResponseEntity<?> addFeature(
            @PathVariable("campaignId") Long campaignId,
            @PathVariable("subclassId") Long subclassId,
            @RequestParam("userId") Long userId,
            @RequestBody FeatureRequestDTO request) {
        return subclassService.addFeature(campaignId, userId, subclassId, request);
    }

    @PutMapping("/{campaignId}/subclasses/{subclassId}/features/{featureId}")
    public ResponseEntity<?> editFeature(
            @PathVariable("campaignId") Long campaignId,
            @PathVariable("subclassId") Long subclassId,
            @PathVariable("featureId") Long featureId,
            @RequestParam("userId") Long userId,
            @RequestBody FeatureRequestDTO request) {
        return subclassService.editFeature(campaignId, userId, subclassId, featureId, request);
    }

    @DeleteMapping("/{campaignId}/subclasses/{subclassId}/features/{featureId}")
    public ResponseEntity<?> removeFeature(
            @PathVariable("campaignId") Long campaignId,
            @PathVariable("subclassId") Long subclassId,
            @PathVariable("featureId") Long featureId,
            @RequestParam("userId") Long userId) {
        return subclassService.removeFeature(campaignId, userId, subclassId, featureId);
    }

    @PostMapping("/{campaignId}/subclasses/{subclassId}/features/{choiceId}/options")
    public ResponseEntity<?> addOption(
            @PathVariable("campaignId") Long campaignId,
            @PathVariable("subclassId") Long subclassId,
            @PathVariable("choiceId") Long choiceId,
            @RequestParam("userId") Long userId,
            @RequestBody OptionRequestDTO request) {
        return subclassService.addOption(campaignId, userId, subclassId, choiceId, request);
    }

    @PostMapping("/{campaignId}/subclasses/{subclassId}/features/{featureId}/actions")
    public ResponseEntity<?> addAction(
            @PathVariable("campaignId") Long campaignId,
            @PathVariable("subclassId") Long subclassId,
            @PathVariable("featureId") Long featureId,
            @RequestParam("userId") Long userId,
            @RequestBody ActionRequestDTO request) {
        return subclassService.addAction(campaignId, userId, subclassId, featureId, request);
    }

    @PutMapping("/{campaignId}/subclasses/{subclassId}/features/{featureId}/actions/{actionId}")
    public ResponseEntity<?> editAction(
            @PathVariable("campaignId") Long campaignId,
            @PathVariable("subclassId") Long subclassId,
            @PathVariable("featureId") Long featureId,
            @PathVariable("actionId") Long actionId,
            @RequestParam("userId") Long userId,
            @RequestBody ActionRequestDTO request) {
        return subclassService.editAction(campaignId, userId, subclassId, featureId, actionId, request);
    }

    @DeleteMapping("/{campaignId}/subclasses/{subclassId}/features/{featureId}/actions/{actionId}")
    public ResponseEntity<?> removeAction(
            @PathVariable("campaignId") Long campaignId,
            @PathVariable("subclassId") Long subclassId,
            @PathVariable("featureId") Long featureId,
            @PathVariable("actionId") Long actionId,
            @RequestParam("userId") Long userId) {
        return subclassService.removeAction(campaignId, userId, subclassId, featureId, actionId);
    }

    @PostMapping("/{campaignId}/subclasses/{subclassId}/features/{featureId}/passives")
    public ResponseEntity<?> addPassive(
            @PathVariable("campaignId") Long campaignId,
            @PathVariable("subclassId") Long subclassId,
            @PathVariable("featureId") Long featureId,
            @RequestParam("userId") Long userId,
            @RequestBody PassiveRequestDTO request) {
        return subclassService.addPassive(campaignId, userId, subclassId, featureId, request);
    }

    @PutMapping("/{campaignId}/subclasses/{subclassId}/features/{featureId}/passives/{passiveId}")
    public ResponseEntity<?> editPassive(
            @PathVariable("campaignId") Long campaignId,
            @PathVariable("subclassId") Long subclassId,
            @PathVariable("featureId") Long featureId,
            @PathVariable("passiveId") Long passiveId,
            @RequestParam("userId") Long userId,
            @RequestBody PassiveRequestDTO request) {
        return subclassService.editPassive(campaignId, userId, subclassId, featureId, passiveId, request);
    }

    @DeleteMapping("/{campaignId}/subclasses/{subclassId}/features/{featureId}/passives/{passiveId}")
    public ResponseEntity<?> removePassive(
            @PathVariable("campaignId") Long campaignId,
            @PathVariable("subclassId") Long subclassId,
            @PathVariable("featureId") Long featureId,
            @PathVariable("passiveId") Long passiveId,
            @RequestParam("userId") Long userId) {
        return subclassService.removePassive(campaignId, userId, subclassId, featureId, passiveId);
    }

    @PostMapping("/{campaignId}/subclasses/{subclassId}/features/{featureId}/passives/{passiveId}/effects")
    public ResponseEntity<?> addEffect(
            @PathVariable("campaignId") Long campaignId,
            @PathVariable("subclassId") Long subclassId,
            @PathVariable("featureId") Long featureId,
            @PathVariable("passiveId") Long passiveId,
            @RequestParam("userId") Long userId,
            @RequestBody EffectRequestDTO request) {
        return subclassService.addEffect(campaignId, userId, subclassId, featureId, passiveId, request);
    }

    @PutMapping("/{campaignId}/subclasses/{subclassId}/features/{featureId}/passives/{passiveId}/effects/{effectType}/{effectId}")
    public ResponseEntity<?> editEffect(
            @PathVariable("campaignId") Long campaignId,
            @PathVariable("subclassId") Long subclassId,
            @PathVariable("featureId") Long featureId,
            @PathVariable("passiveId") Long passiveId,
            @PathVariable("effectType") String effectType,
            @PathVariable("effectId") Long effectId,
            @RequestParam("userId") Long userId,
            @RequestBody EffectRequestDTO request) {
        return subclassService.editEffect(campaignId, userId, subclassId, featureId, passiveId, effectType, effectId, request);
    }

    @DeleteMapping("/{campaignId}/subclasses/{subclassId}/features/{featureId}/passives/{passiveId}/effects/{effectType}/{effectId}")
    public ResponseEntity<?> removeEffect(
            @PathVariable("campaignId") Long campaignId,
            @PathVariable("subclassId") Long subclassId,
            @PathVariable("featureId") Long featureId,
            @PathVariable("passiveId") Long passiveId,
            @PathVariable("effectType") String effectType,
            @PathVariable("effectId") Long effectId,
            @RequestParam("userId") Long userId) {
        return subclassService.removeEffect(campaignId, userId, subclassId, featureId, passiveId, effectType, effectId);
    }
}
