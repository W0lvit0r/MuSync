package org.wolvitor.Modifications.entities;

import org.junit.jupiter.api.Test;
import org.wolvitor.enums.ModificationOrigin;
import org.wolvitor.enums.ModificationType;

import static org.assertj.core.api.Assertions.assertThat;

class ModificationTest {

    @Test
    void exposesEveryFieldThroughItsGettersAndSetters() {
        Modification modification = new Modification();
        modification.setType(ModificationType.BONUS);
        modification.setOrigin(ModificationOrigin.MANUAL);
        modification.setValue(2);
        modification.setLabel("+2 from Bless");

        assertThat(modification.getType()).isEqualTo(ModificationType.BONUS);
        assertThat(modification.getOrigin()).isEqualTo(ModificationOrigin.MANUAL);
        assertThat(modification.getValue()).isEqualTo(2);
        assertThat(modification.getLabel()).isEqualTo("+2 from Bless");
        assertThat(modification.getSourceFeature()).isNull();
    }
}
