package org.wolvitor.CharacterSheet.services;

import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import org.wolvitor.CharacterSheet.entities.SkillDefinition;
import org.wolvitor.CharacterSheet.repos.SkillDefinitionRepository;
import org.wolvitor.dtos.CharacterSheet.SkillDefinitionDTO;

import java.util.Comparator;
import java.util.List;

// SkillDefinition is global reference data -- no campaignId, identical for
// every campaign and every user -- so this list needs no campaign/DM/member
// check, unlike every other GET in this API. It's still gated by the global
// JwtInterceptor (any authenticated caller may list it), same as every
// other /api/** route.
@Service
@RequiredArgsConstructor
public class SkillDefinitionService {

    private final SkillDefinitionRepository skillDefinitionRepository;

    public ResponseEntity<?> listSkillDefinitions() {
        List<SkillDefinitionDTO> dtos = skillDefinitionRepository.findAll().stream()
                .sorted(Comparator.comparing(SkillDefinition::getName))
                .map(this::toDto)
                .toList();
        return ResponseEntity.ok(dtos);
    }

    private SkillDefinitionDTO toDto(SkillDefinition entity) {
        return new SkillDefinitionDTO(entity.getId(), entity.getName(), entity.getMainAbility());
    }
}
