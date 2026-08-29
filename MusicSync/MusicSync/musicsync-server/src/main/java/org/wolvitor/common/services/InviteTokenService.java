package org.wolvitor.common.services;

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

    public boolean useCode(String code) {
        InviteToken token = getByCode(code);
        if(token != null) {
            token.setUsed(true);
            return true;
        }
        return false;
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
