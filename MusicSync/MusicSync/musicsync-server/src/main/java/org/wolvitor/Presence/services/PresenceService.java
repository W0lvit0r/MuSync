package org.wolvitor.Presence.services;

import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

// In-memory only, deliberately: "currently loaded into the campaign" is a live
// presence signal, not persisted state, and this server runs as a single
// instance. A restart clearing the board (everyone has to reconnect anyway)
// is the correct behavior here, not a bug.
@Service
public class PresenceService {

    private record PresenceEntry(Long campaignId, Long userId) {
    }

    private final Map<String, PresenceEntry> sessions = new ConcurrentHashMap<>();
    private final Map<Long, Map<Long, Set<String>>> byCampaign = new ConcurrentHashMap<>();

    public void join(String sessionId, Long campaignId, Long userId) {
        leave(sessionId);
        sessions.put(sessionId, new PresenceEntry(campaignId, userId));
        byCampaign.computeIfAbsent(campaignId, c -> new ConcurrentHashMap<>())
                .computeIfAbsent(userId, u -> ConcurrentHashMap.newKeySet())
                .add(sessionId);
    }

    /**
     * Removes a session's presence. Returns the campaignId it was part of
     * (so the caller knows which campaign's board to re-broadcast), or null
     * if the session wasn't tracked.
     */
    public Long leave(String sessionId) {
        PresenceEntry entry = sessions.remove(sessionId);
        if (entry == null) {
            return null;
        }

        Map<Long, Set<String>> usersInCampaign = byCampaign.get(entry.campaignId());
        if (usersInCampaign != null) {
            Set<String> sessionIds = usersInCampaign.get(entry.userId());
            if (sessionIds != null) {
                sessionIds.remove(sessionId);
                if (sessionIds.isEmpty()) {
                    usersInCampaign.remove(entry.userId());
                }
            }
            if (usersInCampaign.isEmpty()) {
                byCampaign.remove(entry.campaignId());
            }
        }
        return entry.campaignId();
    }

    public List<Long> onlineUserIds(Long campaignId) {
        Map<Long, Set<String>> usersInCampaign = byCampaign.get(campaignId);
        if (usersInCampaign == null) {
            return List.of();
        }
        return List.copyOf(usersInCampaign.keySet());
    }
}
