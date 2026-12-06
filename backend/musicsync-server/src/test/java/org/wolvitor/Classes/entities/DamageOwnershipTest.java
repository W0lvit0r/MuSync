package org.wolvitor.Classes.entities;

import org.junit.jupiter.api.Test;
import org.wolvitor.Spells.entities.Spell;
import org.wolvitor.enums.ValueSource;

import static org.assertj.core.api.Assertions.assertThat;

class DamageOwnershipTest {

    @Test
    void aDamageOwnedByAnActionHasExactlyOneOwner() {
        Damage damage = new Damage();
        damage.setAction(new Action());

        assertThat(damage.hasExactlyOneOwner()).isTrue();
    }

    @Test
    void aDamageOwnedByASpellHasExactlyOneOwner() {
        Damage damage = new Damage();
        damage.setSpell(new Spell());

        assertThat(damage.hasExactlyOneOwner()).isTrue();
    }

    @Test
    void aDamageOwnedByBothIsRejected() {
        Damage damage = new Damage();
        damage.setAction(new Action());
        damage.setSpell(new Spell());

        assertThat(damage.hasExactlyOneOwner()).isFalse();
    }

    @Test
    void anOrphanDamageIsRejected() {
        assertThat(new Damage().hasExactlyOneOwner()).isFalse();
    }

    @Test
    void valueSourceDefaultsToFlatSoExistingRowsKeepTheirMeaning() {
        assertThat(new Damage().getValueSource()).isEqualTo(ValueSource.FLAT);
    }

    @Test
    void castQuantityDefaultsToOne() {
        assertThat(new Damage().getCastQuantity()).isEqualTo(1);
    }
}
