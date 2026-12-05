package org.wolvitor.common.repos;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.boot.test.autoconfigure.orm.jpa.TestEntityManager;
import org.wolvitor.common.entitites.Campaign;
import org.wolvitor.common.entitites.User;

import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

@DataJpaTest
class CampaignRepositoryMembershipTest {

    @Autowired
    private CampaignRepository campaignRepository;

    @Autowired
    private TestEntityManager entityManager;

    private User user(String name) {
        User user = new User();
        user.setName(name);
        user.setAccepted(true);
        return entityManager.persist(user);
    }

    @Test
    void membersAndOwnerAreMembersOthersAreNot() {
        User dm = user("dm");
        User player = user("player");
        User stranger = user("stranger");
        Campaign campaign = entityManager.persist(new Campaign("Test", "code",
                new ArrayList<>(List.of(dm, player)), dm, new ArrayList<>(), null));
        entityManager.flush();

        assertThat(campaignRepository.isMember(campaign.getId(), dm.getId())).isTrue();
        assertThat(campaignRepository.isMember(campaign.getId(), player.getId())).isTrue();
        assertThat(campaignRepository.isMember(campaign.getId(), stranger.getId())).isFalse();
        assertThat(campaignRepository.isMember(campaign.getId() + 1000, dm.getId())).isFalse();

        assertThat(campaignRepository.isOwner(campaign.getId(), dm.getId())).isTrue();
        assertThat(campaignRepository.isOwner(campaign.getId(), player.getId())).isFalse();
    }
}
