package org.wolvitor.common.repos;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.wolvitor.common.entitites.InviteToken;

import static org.assertj.core.api.Assertions.assertThat;

@DataJpaTest
class InviteTokenRepositoryTest {

    @Autowired
    private InviteTokenRepository inviteTokenRepository;

    @Test
    void aCodeCanOnlyBeUsedOnce() {
        InviteToken token = new InviteToken();
        token.setCode("abc");
        inviteTokenRepository.saveAndFlush(token);

        assertThat(inviteTokenRepository.markUsed("abc")).isEqualTo(1);
        assertThat(inviteTokenRepository.markUsed("abc")).isZero();
    }

    @Test
    void unknownCodeIsNotUsable() {
        assertThat(inviteTokenRepository.markUsed("does-not-exist")).isZero();
    }
}
