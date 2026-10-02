package org.wolvitor.CharacterSheet.services;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.web.multipart.MultipartFile;
import org.wolvitor.CharacterSheet.entities.Character;
import org.wolvitor.CharacterSheet.repos.CharacterRepository;
import org.wolvitor.CharacterSheet.utils.CharacterDtoAssembler;
import org.wolvitor.common.entitites.Campaign;
import org.wolvitor.common.repos.CampaignRepository;
import org.wolvitor.dtos.CharacterSheet.CharacterDTO;

import java.io.IOException;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class CharacterServiceTest {

    @Mock
    private CampaignRepository campaignRepository;

    @Mock
    private CharacterImportService characterImportService;

    @Mock
    private CharacterRepository characterRepository;

    @Mock
    private CharacterDtoAssembler characterDtoAssembler;

    private CharacterService service() {
        return new CharacterService(campaignRepository, characterImportService, characterRepository, characterDtoAssembler);
    }

    private Campaign campaign() {
        return new Campaign(1L, "Test Campaign", "code", List.of(), null, List.of(), null);
    }

    @Test
    void importCharacterSuccessReturns201WithDto() throws Exception {
        when(campaignRepository.findById(1L)).thenReturn(Optional.of(campaign()));
        MultipartFile file = new MockMultipartFile("file", "sheet.pdf", "application/pdf", "bytes".getBytes());
        Character character = new Character();
        character.setName("Gordon Tumbleweed");
        when(characterImportService.importFromPdf(file, 1L, 5L)).thenReturn(character);
        CharacterDTO dto = new CharacterDTO();
        dto.setName("Gordon Tumbleweed");
        when(characterDtoAssembler.toDto(character)).thenReturn(dto);

        ResponseEntity<?> response = service().importCharacter(1L, 5L, file);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        assertThat(((CharacterDTO) response.getBody()).getName()).isEqualTo("Gordon Tumbleweed");
    }

    @Test
    void importCharacterMissingCampaignIs404() {
        when(campaignRepository.findById(1L)).thenReturn(Optional.empty());

        ResponseEntity<?> response = service().importCharacter(
                1L, 5L, new MockMultipartFile("file", "sheet.pdf", "application/pdf", "bytes".getBytes()));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
    }

    @Test
    void importCharacterEmptyFileIsBadRequest() {
        when(campaignRepository.findById(1L)).thenReturn(Optional.of(campaign()));

        ResponseEntity<?> response = service().importCharacter(
                1L, 5L, new MockMultipartFile("file", "sheet.pdf", "application/pdf", new byte[0]));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
    }

    @Test
    void importCharacterIOExceptionFromImporterIsBadRequest() throws Exception {
        when(campaignRepository.findById(1L)).thenReturn(Optional.of(campaign()));
        MultipartFile file = new MockMultipartFile("file", "sheet.pdf", "application/pdf", "bytes".getBytes());
        when(characterImportService.importFromPdf(file, 1L, 5L)).thenThrow(new IOException("bad pdf"));

        ResponseEntity<?> response = service().importCharacter(1L, 5L, file);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(((Map<?, ?>) response.getBody()).get("message")).isEqualTo("Could not read the uploaded PDF: bad pdf");
    }

    @Test
    void importCharacterRuntimeExceptionFromImporterIsBadRequest() throws Exception {
        when(campaignRepository.findById(1L)).thenReturn(Optional.of(campaign()));
        MultipartFile file = new MockMultipartFile("file", "sheet.pdf", "application/pdf", "bytes".getBytes());
        when(characterImportService.importFromPdf(file, 1L, 5L)).thenThrow(new IllegalStateException("SkillDefinition not seeded"));

        ResponseEntity<?> response = service().importCharacter(1L, 5L, file);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(((Map<?, ?>) response.getBody()).get("message"))
                .isEqualTo("Could not import the uploaded PDF: SkillDefinition not seeded");
    }

    @Test
    void getCharactersSuccessReturns200WithDtos() {
        when(campaignRepository.findById(1L)).thenReturn(Optional.of(campaign()));
        Character character = new Character();
        character.setName("Gordon Tumbleweed");
        when(characterRepository.findByCampaignIdAndOwnerIdOrderByIdAsc(1L, 5L)).thenReturn(List.of(character));
        CharacterDTO dto = new CharacterDTO();
        dto.setName("Gordon Tumbleweed");
        when(characterDtoAssembler.toDto(character)).thenReturn(dto);

        ResponseEntity<?> response = service().getCharacters(1L, 5L);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        @SuppressWarnings("unchecked")
        List<CharacterDTO> body = (List<CharacterDTO>) response.getBody();
        assertThat(body).extracting(CharacterDTO::getName).containsExactly("Gordon Tumbleweed");
    }

    @Test
    void getCharactersReturnsEmptyListWhenPlayerHasNoneInThatCampaign() {
        when(campaignRepository.findById(1L)).thenReturn(Optional.of(campaign()));
        when(characterRepository.findByCampaignIdAndOwnerIdOrderByIdAsc(1L, 5L)).thenReturn(List.of());

        ResponseEntity<?> response = service().getCharacters(1L, 5L);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat((List<?>) response.getBody()).isEmpty();
    }

    @Test
    void getCharactersMissingCampaignIs404() {
        when(campaignRepository.findById(1L)).thenReturn(Optional.empty());

        ResponseEntity<?> response = service().getCharacters(1L, 5L);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
    }
}
