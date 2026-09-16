package org.wolvitor.CharacterSheet.controller;

import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.wolvitor.CharacterSheet.services.SkillDefinitionService;

@RestController
@RequestMapping("api")
@RequiredArgsConstructor
public class SkillDefinitionController {

    private final SkillDefinitionService skillDefinitionService;

    @GetMapping("/skill-definitions")
    public ResponseEntity<?> listSkillDefinitions() {
        return skillDefinitionService.listSkillDefinitions();
    }
}
