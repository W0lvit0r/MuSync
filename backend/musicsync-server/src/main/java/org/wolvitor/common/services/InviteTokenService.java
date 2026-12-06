package org.wolvitor.common.services;

import org.springframework.transaction.annotation.Transactional;

import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Service;
import org.wolvitor.common.entitites.InviteToken;
import org.wolvitor.common.repos.InviteTokenRepository;
import org.wolvitor.common.utils.AuthUtils;

import java.util.List;

@Service
@RequiredArgsConstructor
public class InviteTokenService {

    @Autowired
    private final InviteTokenRepository inviteTokenRepository;

    public List<InviteToken> getAllInviteTokens() {
        return inviteTokenRepository.findAll();
    }

    public InviteToken getByCode(String code) {
        for(InviteToken token : getAllInviteTokens()) {
            if(token.getCode().equals(code) && !token.isUsed()) {
                return token;
            }
        }
        return null;
    }

    public InviteToken saveInviteToken (String code){
        InviteToken inviteTokenToSave = new InviteToken();
        inviteTokenToSave.setCode(code);
        inviteTokenToSave.setUsed(false);

        return inviteTokenRepository.save(inviteTokenToSave);
    }

    /**
     * Consumes an invite code. Must run inside the caller's transaction, so a
     * sign-up that fails afterwards also gives the code back.
     */
    @Transactional
    public boolean useCode(String code) {
        if (code == null || code.isBlank()) {
            return false;
        }
        return inviteTokenRepository.markUsed(code) == 1;
    }

    private void createInviteTokens(int amount) {
        for(int i = 0; i < amount; i++) {
            saveInviteToken(AuthUtils.generateRandomCode(32));
        }
    }

    @EventListener
    public void createStandardInviteTokens(ApplicationReadyEvent event) {
        if(getAllInviteTokens().isEmpty()) {
            createInviteTokens(20);
        }
    }
}
