package org.wolvitor.Presence.controller;

import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.wolvitor.Presence.services.PlayerBoardService;
import org.wolvitor.dtos.Presence.OnlinePlayerDTO;

import java.util.List;

@RestController
@RequestMapping("api")
@RequiredArgsConstructor
public class PlayerBoardController {

    private final PlayerBoardService playerBoardService;

    @GetMapping("/{campaignId}/players/online")
    public List<OnlinePlayerDTO> getOnlinePlayers(@PathVariable("campaignId") Long campaignId) {
        return playerBoardService.getOnlinePlayers(campaignId);
    }
}
