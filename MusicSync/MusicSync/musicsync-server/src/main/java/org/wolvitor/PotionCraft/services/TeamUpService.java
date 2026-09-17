package org.wolvitor.PotionCraft.services;

import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.wolvitor.Inventory.entities.InventoryItem;
import org.wolvitor.Inventory.repos.InventoryItemRepository;
import org.wolvitor.PotionCraft.entities.PlayerRecipeProgress;
import org.wolvitor.PotionCraft.entities.Recipe;
import org.wolvitor.PotionCraft.entities.RecipeIngredient;
import org.wolvitor.PotionCraft.entities.TeamUpParticipant;
import org.wolvitor.PotionCraft.entities.TeamUpSession;
import org.wolvitor.PotionCraft.repos.PlayerRecipeProgressRepository;
import org.wolvitor.PotionCraft.repos.RecipeRepository;
import org.wolvitor.PotionCraft.repos.TeamUpParticipantRepository;
import org.wolvitor.PotionCraft.repos.TeamUpSessionRepository;
import org.wolvitor.common.entitites.CatalogItem;
import org.wolvitor.common.entitites.Campaign;
import org.wolvitor.common.repos.CampaignRepository;
import org.wolvitor.common.utils.CampaignAuthUtils;
import org.wolvitor.common.utils.CatalogItemMapper;
import org.wolvitor.dtos.PotionCraft.InitiateTeamUpRequestDTO;
import org.wolvitor.dtos.PotionCraft.TeamUpParticipantRollDTO;
import org.wolvitor.dtos.PotionCraft.TeamUpParticipantRollResultDTO;
import org.wolvitor.dtos.PotionCraft.TeamUpRollRequestDTO;
import org.wolvitor.dtos.PotionCraft.TeamUpRollResponseDTO;
import org.wolvitor.dtos.PotionCraft.TeamUpSessionDTO;
import org.wolvitor.enums.BrewOutcome;
import org.wolvitor.enums.TeamUpMode;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class TeamUpService {

    private final TeamUpSessionRepository teamUpSessionRepository;
    private final TeamUpParticipantRepository teamUpParticipantRepository;
    private final RecipeRepository recipeRepository;
    private final PlayerRecipeProgressRepository playerRecipeProgressRepository;
    private final InventoryItemRepository inventoryItemRepository;
    private final CampaignRepository campaignRepository;
    private final DiceRoller diceRoller;
    private final TeamUpDtoAssembler teamUpDtoAssembler;
    private final TeamUpBroadcaster teamUpBroadcaster;

    @Transactional
    public ResponseEntity<?> initiate(Long campaignId, Long requesterUserId, InitiateTeamUpRequestDTO request) {
        Optional<Campaign> campaignOptional = campaignRepository.findById(campaignId);
        if (campaignOptional.isEmpty()) {
            return ResponseEntity.notFound().build();
        }
        if (!CampaignAuthUtils.isDungeonMaster(campaignOptional.get(), requesterUserId)) {
            return forbidden("only the campaign's DM can initiate a Team-Up");
        }

        if (request.getRecipeId() == null) {
            return badRequest("recipeId is required");
        }
        List<Long> participantUserIds = request.getParticipantUserIds();
        if (participantUserIds == null || participantUserIds.size() < 2) {
            return badRequest("at least 2 players must be selected");
        }
        if (participantUserIds.size() > 4) {
            return badRequest("at most 4 players can team up");
        }
        if (new HashSet<>(participantUserIds).size() != participantUserIds.size()) {
            return badRequest("a player can only be selected once");
        }

        Optional<Recipe> recipeOptional = recipeRepository.findById(request.getRecipeId());
        if (recipeOptional.isEmpty()
                || recipeOptional.get().getCampaign() == null
                || !recipeOptional.get().getCampaign().getId().equals(campaignId)) {
            return ResponseEntity.notFound().build();
        }
        Recipe recipe = recipeOptional.get();

        for (Long userId : participantUserIds) {
            if (teamUpParticipantRepository.findByCampaignIdAndUserId(campaignId, userId).isPresent()) {
                return conflict("a selected player is already in another Team-Up in this campaign");
            }
        }

        Boolean everyoneLearned = null;
        for (Long userId : participantUserIds) {
            boolean userLearned = playerRecipeProgressRepository
                    .findByCampaignIdAndUserIdAndRecipeId(campaignId, userId, request.getRecipeId())
                    .map(PlayerRecipeProgress::getLearned)
                    .map(Boolean.TRUE::equals)
                    .orElse(false);
            if (everyoneLearned == null) {
                everyoneLearned = userLearned;
            } else if (!everyoneLearned.equals(userLearned)) {
                return conflict("all selected players must share the same learned status for this recipe");
            }
        }

        TeamUpMode mode = Boolean.TRUE.equals(everyoneLearned) ? TeamUpMode.BREWING : TeamUpMode.LEARNING;

        if (mode == TeamUpMode.BREWING) {
            Map<Long, InventoryItem> holdingsByCatalogItemId = new HashMap<>();
            for (RecipeIngredient ingredient : recipe.getIngredients()) {
                Long catalogItemId = ingredient.getCatalogItem().getId();
                Optional<InventoryItem> holding = inventoryItemRepository
                        .findFirstByCampaignIdAndUserIdAndCharacterIdIsNullAndCatalogItem_IdAndStackableTrue(
                                campaignId, InventoryItem.PARTY_USER_ID, catalogItemId);
                if (holding.isEmpty() || holding.get().getQuantity() < ingredient.getQuantity()) {
                    return conflict("insufficient ingredients in the party inventory");
                }
                holdingsByCatalogItemId.put(catalogItemId, holding.get());
            }
            for (RecipeIngredient ingredient : recipe.getIngredients()) {
                InventoryItem holding = holdingsByCatalogItemId.get(ingredient.getCatalogItem().getId());
                holding.setQuantity(holding.getQuantity() - ingredient.getQuantity());
                inventoryItemRepository.save(holding);
            }
        }

        TeamUpSession session = new TeamUpSession(null, campaignId, request.getRecipeId(), mode, 0,
                mode == TeamUpMode.BREWING ? 0 : null);
        session = teamUpSessionRepository.save(session);
        for (Long userId : participantUserIds) {
            teamUpParticipantRepository.save(new TeamUpParticipant(null, session.getId(), campaignId, userId, null));
        }

        TeamUpSessionDTO dto = teamUpDtoAssembler.toDto(session);
        teamUpBroadcaster.broadcast(campaignId, dto);
        return ResponseEntity.status(HttpStatus.CREATED).body(dto);
    }

    @Transactional
    public ResponseEntity<?> roll(Long campaignId, Long sessionId, Long requesterUserId, TeamUpRollRequestDTO request) {
        Optional<Campaign> campaignOptional = campaignRepository.findById(campaignId);
        if (campaignOptional.isEmpty()) {
            return ResponseEntity.notFound().build();
        }
        if (!CampaignAuthUtils.isDungeonMaster(campaignOptional.get(), requesterUserId)) {
            return forbidden("only the campaign's DM can roll for a Team-Up");
        }

        Optional<TeamUpSession> sessionOptional = teamUpSessionRepository.findByIdAndCampaignId(sessionId, campaignId);
        if (sessionOptional.isEmpty()) {
            return ResponseEntity.notFound().build();
        }
        TeamUpSession session = sessionOptional.get();

        List<TeamUpParticipant> participants = teamUpParticipantRepository.findByTeamUpSessionId(sessionId);
        Set<Long> participantIds = participants.stream().map(TeamUpParticipant::getUserId).collect(Collectors.toSet());

        List<TeamUpParticipantRollDTO> rolls = request.getRolls();
        if (rolls == null || rolls.isEmpty()) {
            return badRequest("rolls are required");
        }
        Set<Long> rollUserIds = rolls.stream().map(TeamUpParticipantRollDTO::getUserId).collect(Collectors.toSet());
        if (!rollUserIds.equals(participantIds)) {
            return badRequest("rolls must cover exactly the current Team-Up participants");
        }
        for (TeamUpParticipantRollDTO r : rolls) {
            if (r.getDie() == null) {
                return badRequest("die is required for every participant");
            }
            if (r.getBonus() == null || r.getBonus() < 0 || r.getBonus() > 5) {
                return badRequest("bonus must be between 0 and 5 for every participant");
            }
        }

        Optional<Recipe> recipeOptional = recipeRepository.findById(session.getRecipeId());
        if (recipeOptional.isEmpty()) {
            return conflict("recipe no longer exists");
        }
        Recipe recipe = recipeOptional.get();

        List<TeamUpParticipantRollResultDTO> results = new ArrayList<>();
        Map<Long, Integer> totalsByUser = new HashMap<>();
        for (TeamUpParticipantRollDTO r : rolls) {
            int roll = diceRoller.roll(r.getDie());
            int total = roll + r.getBonus();
            totalsByUser.put(r.getUserId(), total);
            results.add(new TeamUpParticipantRollResultDTO(r.getUserId(), roll, r.getBonus(), total));
        }
        int highest = totalsByUser.values().stream().mapToInt(Integer::intValue).max().orElse(0);

        for (TeamUpParticipant participant : participants) {
            participant.setLastRoll(totalsByUser.get(participant.getUserId()));
            teamUpParticipantRepository.save(participant);
        }

        if (session.getMode() == TeamUpMode.LEARNING) {
            return rollLearning(campaignId, session, recipe, participantIds, highest, results);
        }
        return rollBrewing(campaignId, session, recipe, participants, highest, results);
    }

    private ResponseEntity<?> rollLearning(Long campaignId, TeamUpSession session, Recipe recipe,
                                            Set<Long> participantIds, int highest,
                                            List<TeamUpParticipantRollResultDTO> results) {
        List<Long> finished = new ArrayList<>();
        for (Long userId : participantIds) {
            PlayerRecipeProgress progress = playerRecipeProgressRepository
                    .findByCampaignIdAndUserIdAndRecipeId(campaignId, userId, session.getRecipeId())
                    .orElseGet(() -> new PlayerRecipeProgress(null, campaignId, userId, session.getRecipeId(), 0, false));
            int currentAmount = progress.getLearnedAmount() != null ? progress.getLearnedAmount() : 0;
            int newAmount = currentAmount + highest;
            boolean nowLearned = newAmount >= recipe.getDc();
            progress.setLearnedAmount(newAmount);
            progress.setLearned(nowLearned);
            playerRecipeProgressRepository.save(progress);
            if (nowLearned) {
                finished.add(userId);
            }
        }

        for (Long userId : finished) {
            teamUpParticipantRepository.findByTeamUpSessionIdAndUserId(session.getId(), userId)
                    .ifPresent(teamUpParticipantRepository::delete);
        }

        TeamUpRollResponseDTO response = new TeamUpRollResponseDTO(
                TeamUpMode.LEARNING, results, highest, finished, null, null, null, null);

        boolean everyoneFinished = finished.containsAll(participantIds);
        if (everyoneFinished) {
            closeSession(campaignId, session);
        } else {
            teamUpBroadcaster.broadcast(campaignId, teamUpDtoAssembler.toDto(session));
        }
        return ResponseEntity.ok(response);
    }

    private ResponseEntity<?> rollBrewing(Long campaignId, TeamUpSession session, Recipe recipe,
                                           List<TeamUpParticipant> participants, int highest,
                                           List<TeamUpParticipantRollResultDTO> results) {
        int newProgress = session.getBrewingProgress() + highest;
        int newHours = session.getInvestedHours() + 1;

        if (newProgress > recipe.getDc()) {
            CatalogItem resultItemEntity = recipe.getItemResult();
            if (resultItemEntity != null) {
                addToPartyInventory(campaignId, resultItemEntity, 1);
            }
            TeamUpRollResponseDTO response = new TeamUpRollResponseDTO(
                    TeamUpMode.BREWING, results, highest, List.of(), newHours, newProgress,
                    BrewOutcome.SUCCESS, CatalogItemMapper.toDto(resultItemEntity));
            closeSession(campaignId, session, participants);
            return ResponseEntity.ok(response);
        }

        if (newHours >= recipe.getHours()) {
            TeamUpRollResponseDTO response = new TeamUpRollResponseDTO(
                    TeamUpMode.BREWING, results, highest, List.of(), newHours, newProgress, BrewOutcome.FAILED, null);
            closeSession(campaignId, session, participants);
            return ResponseEntity.ok(response);
        }

        session.setBrewingProgress(newProgress);
        session.setInvestedHours(newHours);
        teamUpSessionRepository.save(session);
        teamUpBroadcaster.broadcast(campaignId, teamUpDtoAssembler.toDto(session));

        TeamUpRollResponseDTO response = new TeamUpRollResponseDTO(
                TeamUpMode.BREWING, results, highest, List.of(), newHours, newProgress, BrewOutcome.IN_PROGRESS, null);
        return ResponseEntity.ok(response);
    }

    @Transactional
    public ResponseEntity<?> abort(Long campaignId, Long sessionId, Long requesterUserId) {
        Optional<Campaign> campaignOptional = campaignRepository.findById(campaignId);
        if (campaignOptional.isEmpty()) {
            return ResponseEntity.notFound().build();
        }
        if (!CampaignAuthUtils.isDungeonMaster(campaignOptional.get(), requesterUserId)) {
            return forbidden("only the campaign's DM can abort a Team-Up");
        }

        Optional<TeamUpSession> sessionOptional = teamUpSessionRepository.findByIdAndCampaignId(sessionId, campaignId);
        if (sessionOptional.isEmpty()) {
            return ResponseEntity.notFound().build();
        }
        TeamUpSession session = sessionOptional.get();

        if (session.getMode() == TeamUpMode.BREWING) {
            recipeRepository.findById(session.getRecipeId()).ifPresent(recipe -> {
                for (RecipeIngredient ingredient : recipe.getIngredients()) {
                    addToPartyInventory(campaignId, ingredient.getCatalogItem(), ingredient.getQuantity());
                }
            });
        }

        closeSession(campaignId, session);
        return ResponseEntity.ok().build();
    }

    private void closeSession(Long campaignId, TeamUpSession session) {
        closeSession(campaignId, session, teamUpParticipantRepository.findByTeamUpSessionId(session.getId()));
    }

    private void closeSession(Long campaignId, TeamUpSession session, List<TeamUpParticipant> participants) {
        TeamUpSessionDTO closingDto = teamUpDtoAssembler.toDto(session);
        closingDto.setActive(false);
        teamUpBroadcaster.broadcast(campaignId, closingDto);

        teamUpParticipantRepository.deleteAll(participants);
        teamUpSessionRepository.delete(session);
    }

    private void addToPartyInventory(Long campaignId, CatalogItem catalogItem, int delta) {
        InventoryItem holding = inventoryItemRepository
                .findFirstByCampaignIdAndUserIdAndCharacterIdIsNullAndCatalogItem_IdAndStackableTrue(
                        campaignId, InventoryItem.PARTY_USER_ID, catalogItem.getId())
                .orElseGet(() -> new InventoryItem(null, campaignId, InventoryItem.PARTY_USER_ID, catalogItem, 0));
        holding.setQuantity(holding.getQuantity() + delta);
        inventoryItemRepository.save(holding);
    }

    private ResponseEntity<?> badRequest(String message) {
        return ResponseEntity.badRequest().body(Map.of("message", message));
    }

    private ResponseEntity<?> forbidden(String message) {
        return ResponseEntity.status(HttpStatus.FORBIDDEN).body(Map.of("message", message));
    }

    private ResponseEntity<?> conflict(String message) {
        return ResponseEntity.status(HttpStatus.CONFLICT).body(Map.of("message", message));
    }
}
