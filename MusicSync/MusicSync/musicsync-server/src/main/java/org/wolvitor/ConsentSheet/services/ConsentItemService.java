package org.wolvitor.ConsentSheet.services;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.wolvitor.ConsentSheet.repos.ConsentItemRepository;
import org.wolvitor.ConsentSheet.repos.ConsentSelectionRepository;
import org.wolvitor.common.repos.CampaignRepository;

// Owns a campaign's ConsentItems: provisioning them on first access, and
// (from MUSYNC-245) the DM's list/add/rename/delete operations on them.
@Service
@RequiredArgsConstructor
@Slf4j
public class ConsentItemService {

    private final ConsentItemRepository consentItemRepository;
    // consentSelectionRepository and campaignRepository are unused until the
    // DM CRUD methods land (MUSYNC-245): deleting an item has to delete the
    // answers for it, and every CRUD entry point is DM-gated on the campaign's
    // owner. They are declared here so the constructor stays stable across
    // both changes.
    private final ConsentSelectionRepository consentSelectionRepository;
    private final CampaignRepository campaignRepository;
    private final ConsentItemProvisioner provisioner;

    // Called by every entry point that touches a campaign's consent sheet.
    // Deliberately NOT @Transactional: the provisioner's transaction has to be
    // allowed to roll back on its own so the catch below is meaningful. If a
    // concurrent first access won the race, its items are committed and this
    // call has nothing left to do - the violation is the success signal.
    public void ensureProvisioned(Long campaignId) {
        if (consentItemRepository.existsByCampaignId(campaignId)) {
            return;
        }
        try {
            provisioner.provision(campaignId);
        } catch (DataIntegrityViolationException e) {
            log.debug("Consent items for campaign {} were provisioned concurrently.", campaignId);
        }
    }
}
