package org.wolvitor.CharacterSheet.services;

import org.apache.pdfbox.pdmodel.PDDocument;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;
import org.wolvitor.CharacterSheet.derived.ImportedValues;
import org.wolvitor.CharacterSheet.entities.Character;
import org.wolvitor.CharacterSheet.entities.CharacterSkill;
import org.wolvitor.CharacterSheet.entities.Class;
import org.wolvitor.CharacterSheet.pdfimport.BattleDefensesImporter;
import org.wolvitor.CharacterSheet.pdfimport.ClassSpellcastingImporter;
import org.wolvitor.CharacterSheet.pdfimport.FeatImporter;
import org.wolvitor.CharacterSheet.pdfimport.IdentityAbilitiesImporter;
import org.wolvitor.CharacterSheet.pdfimport.InventoryProficienciesImporter;
import org.wolvitor.CharacterSheet.pdfimport.PdfFormFields;
import org.wolvitor.CharacterSheet.pdfimport.SkillsImporter;
import org.wolvitor.CharacterSheet.pdfimport.SpeciesImportLinker;
import org.wolvitor.CharacterSheet.repos.CharacterRepository;

import java.io.IOException;
import java.util.List;
import java.util.Map;
import java.util.Set;

// Opens the uploaded PDF exactly once, builds the field map exactly once,
// and hands it to each of the story-scoped importers (identity/abilities,
// species, class/spellcasting, skills, battle defenses,
// inventory/proficiencies, inventory items and feats) -- this is the only
// class that wires PdfFormFields to the importers; every importer itself is
// unit-tested independently, behind a plain Map<String, String>.
@Service
public class CharacterImportService {

    private final CharacterRepository characterRepository;
    private final IdentityAbilitiesImporter identityAbilitiesImporter;
    private final SpeciesImportLinker speciesImportLinker;
    private final ClassSpellcastingImporter classSpellcastingImporter;
    private final SkillsImporter skillsImporter;
    private final BattleDefensesImporter battleDefensesImporter;
    private final InventoryProficienciesImporter inventoryProficienciesImporter;
    private final InventoryImportService inventoryImportService;
    private final FeatImporter featImporter;
    private final ImportAdjustmentService importAdjustmentService;

    public CharacterImportService(
            CharacterRepository characterRepository,
            IdentityAbilitiesImporter identityAbilitiesImporter,
            SpeciesImportLinker speciesImportLinker,
            ClassSpellcastingImporter classSpellcastingImporter,
            SkillsImporter skillsImporter,
            BattleDefensesImporter battleDefensesImporter,
            InventoryProficienciesImporter inventoryProficienciesImporter,
            InventoryImportService inventoryImportService,
            FeatImporter featImporter,
            ImportAdjustmentService importAdjustmentService) {
        this.characterRepository = characterRepository;
        this.identityAbilitiesImporter = identityAbilitiesImporter;
        this.speciesImportLinker = speciesImportLinker;
        this.classSpellcastingImporter = classSpellcastingImporter;
        this.skillsImporter = skillsImporter;
        this.battleDefensesImporter = battleDefensesImporter;
        this.inventoryProficienciesImporter = inventoryProficienciesImporter;
        this.inventoryImportService = inventoryImportService;
        this.featImporter = featImporter;
        this.importAdjustmentService = importAdjustmentService;
    }

    // @Transactional: this method performs multiple independent writes (the
    // custom SkillDefinition saves inside SkillsImporter, then the final
    // characterRepository.save below) -- without a shared transaction
    // boundary, a failure partway through would leave orphan rows.
    @Transactional
    public Character importFromPdf(MultipartFile file, Long campaignId, Long ownerId) throws IOException {
        Character character = new Character();
        character.setImported(true);
        character.setCampaignId(campaignId);
        character.setOwnerId(ownerId);

        Map<String, String> fields;
        try (PDDocument document = PDDocument.load(file.getInputStream())) {
            fields = PdfFormFields.read(document);

            identityAbilitiesImporter.apply(fields, character);
            speciesImportLinker.apply(character);
            battleDefensesImporter.apply(fields, character);
            inventoryProficienciesImporter.apply(fields, character);

            List<Class> classes = classSpellcastingImporter.importClasses(fields, character);
            // Safe only because `character` is always fresh here and no other importer touches these collections; revisit if a future re-import/edit flow ever reuses an existing Character.
            character.getClasses().addAll(classes);

            Set<CharacterSkill> skills = skillsImporter.importSkills(fields, character);
            // Safe only because `character` is always fresh here and no other importer touches these collections; revisit if a future re-import/edit flow ever reuses an existing Character.
            character.getSkills().addAll(skills);

            // Feats D16: after abilities, species, proficiencies, classes
            // and spellcasting, whose results the picks and prerequisites read.
            featImporter.apply(fields, character);
        }

        Character saved = characterRepository.save(character);
        // Inventory entries reference the character, so they need its id
        // (MUSYNC-195). Same transaction: a failure rolls the character back too.
        inventoryImportService.importInventory(fields, saved);
        // D4: keep showing the PDF's numbers; the difference to the derived
        // value is stored as a MANUAL "Imported adjustment" modification.
        importAdjustmentService.apply(saved, ImportedValues.fromStoredColumns(saved));
        return characterRepository.save(saved);
    }
}
