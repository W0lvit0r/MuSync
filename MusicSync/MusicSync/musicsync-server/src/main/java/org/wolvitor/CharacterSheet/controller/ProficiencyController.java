package org.wolvitor.CharacterSheet.controller;

import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.wolvitor.CharacterSheet.services.ProficiencyLabelService;
import org.wolvitor.dtos.CharacterSheet.ProficiencyLabelsDTO;

@RestController
@RequestMapping("api")
@RequiredArgsConstructor
public class ProficiencyController {

    private final ProficiencyLabelService proficiencyLabelService;

    @GetMapping("/proficiencies/labels")
    public ResponseEntity<ProficiencyLabelsDTO> getLabels() {
        return ResponseEntity.ok(proficiencyLabelService.getLabels());
    }
}
