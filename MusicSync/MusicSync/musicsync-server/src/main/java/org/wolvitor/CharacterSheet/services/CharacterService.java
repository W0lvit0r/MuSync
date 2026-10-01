package org.wolvitor.CharacterSheet.services;

import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;
import org.wolvitor.CharacterSheet.entities.Character;
import org.wolvitor.CharacterSheet.repos.CharacterRepository;
import org.wolvitor.CharacterSheet.utils.CharacterDtoAssembler;
import org.wolvitor.common.entitites.Campaign;
import org.wolvitor.common.repos.CampaignRepository;

import java.io.IOException;
import java.util.Map;
import java.util.Optional;

@Service
@RequiredArgsConstructor
public class CharacterService {

    private final CampaignRepository campaignRepository;
    private final CharacterImportService characterImportService;
    private final CharacterRepository characterRepository;
    private final CharacterDtoAssembler characterDtoAssembler;

    // A player can own multiple characters per campaign (MUSYNC-97's
    // import endpoint has no update/overwrite semantics) -- this is the
    // MUSYNC-103 read model the Character Sheet page/Dashboard entry and
    // the display stories (MUSYNC-104-106) consume, listing every
    // character that player has in that campaign rather than picking one.
    public ResponseEntity<?> getCharacters(Long campaignId, Long userId) {
        Optional<Campaign> campaignOptional = campaignRepository.findById(campaignId);
        if (campaignOptional.isEmpty()) {
            return ResponseEntity.notFound().build();
        }
        return ResponseEntity.ok(characterRepository.findByCampaignIdAndOwnerIdOrderByIdAsc(campaignId, userId).stream()
                .map(characterDtoAssembler::toDto)
                .toList());
    }

    public ResponseEntity<?> importCharacter(Long campaignId, Long userId, MultipartFile file) {
        Optional<Campaign> campaignOptional = campaignRepository.findById(campaignId);
        if (campaignOptional.isEmpty()) {
            return ResponseEntity.notFound().build();
        }
        if (file == null || file.isEmpty()) {
            return badRequest("file is required");
        }
        try {
            Character character = characterImportService.importFromPdf(file, campaignId, userId);
            return ResponseEntity.status(HttpStatus.CREATED).body(characterDtoAssembler.toDto(character));
        } catch (IOException e) {
            return badRequest("Could not read the uploaded PDF: " + e.getMessage());
        } catch (RuntimeException e) {
            // Several realistic failure paths aren't IOException: a malformed
            // PDF throwing from PDFBox, an unseeded-skill IllegalStateException,
            // a NumberFormatException, etc. The design doc promises a 400 for
            // "a non-PDF or unparseable file" -- without this, any of those
            // would propagate as an uncaught 500 instead.
            return badRequest("Could not import the uploaded PDF: " + e.getMessage());
        }
    }

    private ResponseEntity<?> badRequest(String message) {
        return ResponseEntity.badRequest().body(Map.of("message", message));
    }
}
