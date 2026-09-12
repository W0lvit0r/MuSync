package org.wolvitor.CharacterSheet.services;

import org.apache.pdfbox.pdmodel.PDDocument;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;
import org.wolvitor.CharacterSheet.entities.Character;
import org.wolvitor.CharacterSheet.entities.CharacterSkill;
import org.wolvitor.CharacterSheet.entities.Class;
import org.wolvitor.CharacterSheet.pdfimport.BattleDefensesImporter;
import org.wolvitor.CharacterSheet.pdfimport.ClassSpellcastingImporter;
import org.wolvitor.CharacterSheet.pdfimport.IdentityAbilitiesImporter;
import org.wolvitor.CharacterSheet.pdfimport.InventoryProficienciesImporter;
import org.wolvitor.CharacterSheet.pdfimport.PdfFormFields;
import org.wolvitor.CharacterSheet.pdfimport.SkillsImporter;
import org.wolvitor.CharacterSheet.repos.CharacterRepository;

import java.io.IOException;
import java.util.List;
import java.util.Map;
import java.util.Set;

// Opens the uploaded PDF exactly once, builds the field map exactly once,
// and hands it to each of the five story-scoped importers -- this is the
// only class that wires PdfFormFields to the importers; every importer
// itself is unit-tested independently, behind a plain Map<String, String>.
@Service
public class CharacterImportService {

    private final CharacterRepository characterRepository;
    private final IdentityAbilitiesImporter identityAbilitiesImporter;
    private final ClassSpellcastingImporter classSpellcastingImporter;
    private final SkillsImporter skillsImporter;
    private final BattleDefensesImporter battleDefensesImporter;
    private final InventoryProficienciesImporter inventoryProficienciesImporter;

    public CharacterImportService(
            CharacterRepository characterRepository,
            IdentityAbilitiesImporter identityAbilitiesImporter,
            ClassSpellcastingImporter classSpellcastingImporter,
            SkillsImporter skillsImporter,
            BattleDefensesImporter battleDefensesImporter,
            InventoryProficienciesImporter inventoryProficienciesImporter) {
        this.characterRepository = characterRepository;
        this.identityAbilitiesImporter = identityAbilitiesImporter;
        this.classSpellcastingImporter = classSpellcastingImporter;
        this.skillsImporter = skillsImporter;
        this.battleDefensesImporter = battleDefensesImporter;
        this.inventoryProficienciesImporter = inventoryProficienciesImporter;
    }

    public Character importFromPdf(MultipartFile file, Long campaignId, Long ownerId) throws IOException {
        Character character = new Character();
        character.setCampaignId(campaignId);
        character.setOwnerId(ownerId);

        try (PDDocument document = PDDocument.load(file.getInputStream())) {
            Map<String, String> fields = PdfFormFields.read(document);

            identityAbilitiesImporter.apply(fields, character);
            battleDefensesImporter.apply(fields, character);
            inventoryProficienciesImporter.apply(fields, character);

            List<Class> classes = classSpellcastingImporter.importClasses(fields, character);
            character.getClasses().addAll(classes);

            Set<CharacterSkill> skills = skillsImporter.importSkills(fields, character);
            character.getSkills().addAll(skills);
        }

        return characterRepository.save(character);
    }
}
