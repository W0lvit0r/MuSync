package org.wolvitor.ConsentSheet.services;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataIntegrityViolationException;
import org.wolvitor.ConsentSheet.repos.ConsentItemRepository;
import org.wolvitor.ConsentSheet.repos.ConsentSelectionRepository;
import org.wolvitor.common.repos.CampaignRepository;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ConsentItemServiceTest {

    @Mock
    private ConsentItemRepository consentItemRepository;

    @Mock
    private ConsentSelectionRepository consentSelectionRepository;

    @Mock
    private CampaignRepository campaignRepository;

    @Mock
    private ConsentItemProvisioner provisioner;

    private ConsentItemService service() {
        return new ConsentItemService(
                consentItemRepository, consentSelectionRepository, campaignRepository, provisioner);
    }

    @Test
    void provisionsACampaignThatHasNoItemsYet() {
        when(consentItemRepository.existsByCampaignId(7L)).thenReturn(false);

        service().ensureProvisioned(7L);

        verify(provisioner).provision(7L);
    }

    @Test
    void isANoOpForAnAlreadyProvisionedCampaign() {
        when(consentItemRepository.existsByCampaignId(7L)).thenReturn(true);

        service().ensureProvisioned(7L);

        verify(provisioner, never()).provision(7L);
    }

    @Test
    void swallowsTheConstraintViolationWhenAConcurrentCallWonTheRace() {
        when(consentItemRepository.existsByCampaignId(7L)).thenReturn(false);
        doThrow(new DataIntegrityViolationException("duplicate key"))
                .when(provisioner).provision(7L);

        assertThatCode(() -> service().ensureProvisioned(7L)).doesNotThrowAnyException();
    }
}
