package org.wolvitor.Notes.services;

import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import org.wolvitor.Notes.entities.NotePage;
import org.wolvitor.Notes.repos.NotePageRepository;
import org.wolvitor.common.entitites.Campaign;
import org.wolvitor.common.repos.CampaignRepository;
import org.wolvitor.dtos.Notes.CreateNotePageRequestDTO;
import org.wolvitor.dtos.Notes.MoveNotePageRequestDTO;
import org.wolvitor.dtos.Notes.NotePageDTO;
import org.wolvitor.dtos.Notes.SetNoteVisibilityRequestDTO;
import org.wolvitor.dtos.Notes.UpdateNotePageRequestDTO;
import org.wolvitor.dtos.Notes.UploadNoteImageResponseDTO;
import org.wolvitor.enums.NoteVisibility;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.time.Instant;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Deque;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class NotePageService {

    private final NotePageRepository notePageRepository;
    private final CampaignRepository campaignRepository;
    private final NoteImageStorageService noteImageStorageService;

    public ResponseEntity<?> getTree(Long campaignId, Long userId, String scope) {
        Optional<Campaign> campaignOptional = campaignRepository.findById(campaignId);
        if (campaignOptional.isEmpty()) {
            return ResponseEntity.notFound().build();
        }
        if (!"personal".equals(scope) && !"party".equals(scope)) {
            return badRequest("scope must be 'personal' or 'party'");
        }

        // party scope only ever fetches PUBLIC pages campaign-wide. Because
        // a page can only be PUBLIC when its parent is also PUBLIC (enforced
        // in setVisibility/movePage below), every such page's parent is
        // guaranteed to be in this same list - there's no orphaned-public-
        // page case to special-case when assembling the forest.
        List<NotePage> pages = "personal".equals(scope)
                ? notePageRepository.findByCampaignIdAndOwnerId(campaignId, userId)
                : notePageRepository.findByCampaignIdAndVisibility(campaignId, NoteVisibility.PUBLIC);

        return ResponseEntity.ok(buildForest(pages));
    }

    public ResponseEntity<?> createPage(Long campaignId, Long userId, CreateNotePageRequestDTO request) {
        Optional<Campaign> campaignOptional = campaignRepository.findById(campaignId);
        if (campaignOptional.isEmpty()) {
            return ResponseEntity.notFound().build();
        }
        if (request.getTitle() == null || request.getTitle().isBlank()) {
            return badRequest("title is required");
        }

        Long parentPageId = request.getParentPageId();
        if (parentPageId != null) {
            Optional<NotePage> parentOptional = findInCampaign(campaignId, parentPageId);
            if (parentOptional.isEmpty()) {
                return ResponseEntity.notFound().build();
            }
            if (!parentOptional.get().getOwnerId().equals(userId)) {
                return badRequest("parent page must belong to you");
            }
        }

        int position = nextPosition(campaignId, userId, parentPageId);
        NotePage page = new NotePage(null, campaignId, userId, request.getTitle(), "", parentPageId, position,
                NoteVisibility.PRIVATE, Instant.now());
        NotePage saved = notePageRepository.save(page);
        return ResponseEntity.status(HttpStatus.CREATED).body(toDto(saved, List.of()));
    }

    public ResponseEntity<?> updatePage(Long campaignId, Long userId, Long pageId, UpdateNotePageRequestDTO request) {
        Optional<NotePage> pageOptional = findInCampaign(campaignId, pageId);
        if (pageOptional.isEmpty()) {
            return ResponseEntity.notFound().build();
        }
        NotePage page = pageOptional.get();
        if (!page.getOwnerId().equals(userId)) {
            return forbidden("only the page's owner can edit it");
        }
        if (request.getTitle() == null && request.getContent() == null) {
            return badRequest("title or content is required");
        }
        if (request.getTitle() != null) {
            if (request.getTitle().isBlank()) {
                return badRequest("title cannot be blank");
            }
            page.setTitle(request.getTitle());
        }
        if (request.getContent() != null) {
            page.setContent(request.getContent());
        }
        page.setUpdatedAt(Instant.now());
        NotePage saved = notePageRepository.save(page);
        return ResponseEntity.ok(toDto(saved, List.of()));
    }

    public ResponseEntity<?> movePage(Long campaignId, Long userId, Long pageId, MoveNotePageRequestDTO request) {
        Optional<NotePage> pageOptional = findInCampaign(campaignId, pageId);
        if (pageOptional.isEmpty()) {
            return ResponseEntity.notFound().build();
        }
        NotePage page = pageOptional.get();
        if (!page.getOwnerId().equals(userId)) {
            return forbidden("only the page's owner can move it");
        }
        if (request.getNewPosition() == null) {
            return badRequest("newPosition is required");
        }

        Long newParentPageId = request.getNewParentPageId();
        NotePage newParent = null;
        if (newParentPageId != null) {
            Optional<NotePage> newParentOptional = findInCampaign(campaignId, newParentPageId);
            if (newParentOptional.isEmpty()) {
                return ResponseEntity.notFound().build();
            }
            newParent = newParentOptional.get();
            if (!newParent.getOwnerId().equals(userId)) {
                return badRequest("new parent page must belong to you");
            }
            if (isSameOrDescendantOf(newParentPageId, pageId)) {
                return badRequest("cannot move a page into itself or one of its own descendants");
            }
            if (page.getVisibility() == NoteVisibility.PUBLIC && newParent.getVisibility() != NoteVisibility.PUBLIC) {
                return conflict("cannot nest a public page under a private page; make the page private first");
            }
        }

        Long oldParentPageId = page.getParentPageId();
        boolean sameParent = Objects.equals(oldParentPageId, newParentPageId);

        List<NotePage> targetSiblings = siblingsExcluding(campaignId, userId, newParentPageId, pageId);
        if (!sameParent) {
            List<NotePage> oldSiblings = siblingsExcluding(campaignId, userId, oldParentPageId, pageId);
            renumber(oldSiblings);
            notePageRepository.saveAll(oldSiblings);
        }
        int insertAt = Math.max(0, Math.min(request.getNewPosition(), targetSiblings.size()));
        targetSiblings.add(insertAt, page);
        renumber(targetSiblings);
        page.setParentPageId(newParentPageId);
        page.setUpdatedAt(Instant.now());
        notePageRepository.saveAll(targetSiblings);

        return ResponseEntity.ok(toDto(page, List.of()));
    }

    public ResponseEntity<?> setVisibility(Long campaignId, Long userId, Long pageId, SetNoteVisibilityRequestDTO request) {
        Optional<NotePage> pageOptional = findInCampaign(campaignId, pageId);
        if (pageOptional.isEmpty()) {
            return ResponseEntity.notFound().build();
        }
        NotePage page = pageOptional.get();
        if (!page.getOwnerId().equals(userId)) {
            return forbidden("only the page's owner can change its visibility");
        }
        NoteVisibility target = request.getVisibility();
        if (target == null) {
            return badRequest("visibility is required");
        }

        if (target == NoteVisibility.PUBLIC && page.getParentPageId() != null) {
            NoteVisibility parentVisibility = notePageRepository.findById(page.getParentPageId())
                    .map(NotePage::getVisibility)
                    .orElse(NoteVisibility.PRIVATE);
            if (parentVisibility != NoteVisibility.PUBLIC) {
                return conflict("cannot make this page public while its parent page is private");
            }
        }
        if (target == NoteVisibility.PRIVATE) {
            boolean hasPublicChild = notePageRepository.findByParentPageId(pageId).stream()
                    .anyMatch(child -> child.getVisibility() == NoteVisibility.PUBLIC);
            if (hasPublicChild) {
                return conflict("cannot make this page private while it has public sub-pages; make them private first");
            }
        }

        page.setVisibility(target);
        page.setUpdatedAt(Instant.now());
        NotePage saved = notePageRepository.save(page);
        return ResponseEntity.ok(toDto(saved, List.of()));
    }

    public ResponseEntity<?> deletePage(Long campaignId, Long userId, Long pageId) {
        Optional<NotePage> pageOptional = findInCampaign(campaignId, pageId);
        if (pageOptional.isEmpty()) {
            return ResponseEntity.notFound().build();
        }
        NotePage page = pageOptional.get();
        if (!page.getOwnerId().equals(userId)) {
            return forbidden("only the page's owner can delete it");
        }

        notePageRepository.deleteAll(collectSubtree(page));

        List<NotePage> siblings = siblingsExcluding(campaignId, userId, page.getParentPageId(), pageId);
        renumber(siblings);
        notePageRepository.saveAll(siblings);

        return ResponseEntity.noContent().build();
    }

    public ResponseEntity<?> uploadImage(Long campaignId, Long userId, Long pageId, MultipartFile file) {
        Optional<NotePage> pageOptional = findInCampaign(campaignId, pageId);
        if (pageOptional.isEmpty()) {
            return ResponseEntity.notFound().build();
        }
        NotePage page = pageOptional.get();
        if (!page.getOwnerId().equals(userId)) {
            return forbidden("only the page's owner can upload images to it");
        }
        try {
            String url = noteImageStorageService.store(file);
            return ResponseEntity.status(HttpStatus.CREATED).body(new UploadNoteImageResponseDTO(url));
        } catch (InvalidImageException e) {
            return badRequest(e.getMessage());
        } catch (IOException e) {
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body(Map.of("message", "Failed to store image."));
        }
    }

    // Cascade delete: removing a page removes every descendant page too
    // (chosen behavior for MUSYNC-79, rather than re-parenting children to
    // the deleted page's parent).
    private List<NotePage> collectSubtree(NotePage root) {
        List<NotePage> subtree = new ArrayList<>();
        Deque<NotePage> queue = new ArrayDeque<>();
        queue.add(root);
        while (!queue.isEmpty()) {
            NotePage current = queue.poll();
            subtree.add(current);
            queue.addAll(notePageRepository.findByParentPageId(current.getId()));
        }
        return subtree;
    }

    // True if candidateId is ancestorId itself, or lies within the subtree
    // rooted at ancestorId (walks candidateId's parent chain upward).
    private boolean isSameOrDescendantOf(Long candidateId, Long ancestorId) {
        Long currentId = candidateId;
        while (currentId != null) {
            if (currentId.equals(ancestorId)) {
                return true;
            }
            currentId = notePageRepository.findById(currentId).map(NotePage::getParentPageId).orElse(null);
        }
        return false;
    }

    private int nextPosition(Long campaignId, Long ownerId, Long parentPageId) {
        return notePageRepository.findByCampaignIdAndOwnerIdAndParentPageId(campaignId, ownerId, parentPageId)
                .stream()
                .mapToInt(NotePage::getPosition)
                .max()
                .orElse(-1) + 1;
    }

    private List<NotePage> siblingsExcluding(Long campaignId, Long ownerId, Long parentPageId, Long excludePageId) {
        return notePageRepository.findByCampaignIdAndOwnerIdAndParentPageId(campaignId, ownerId, parentPageId).stream()
                .filter(sibling -> !sibling.getId().equals(excludePageId))
                .sorted(Comparator.comparing(NotePage::getPosition))
                .collect(Collectors.toCollection(ArrayList::new));
    }

    private void renumber(List<NotePage> orderedSiblings) {
        for (int i = 0; i < orderedSiblings.size(); i++) {
            orderedSiblings.get(i).setPosition(i);
        }
    }

    private Optional<NotePage> findInCampaign(Long campaignId, Long pageId) {
        return notePageRepository.findById(pageId).filter(page -> page.getCampaignId().equals(campaignId));
    }

    private List<NotePageDTO> buildForest(List<NotePage> pages) {
        Map<Long, List<NotePage>> childrenByParentId = new HashMap<>();
        for (NotePage page : pages) {
            childrenByParentId.computeIfAbsent(page.getParentPageId(), key -> new ArrayList<>()).add(page);
        }
        List<NotePage> roots = childrenByParentId.getOrDefault(null, List.of()).stream()
                .sorted(Comparator.comparing(NotePage::getOwnerId).thenComparing(NotePage::getPosition))
                .toList();
        return roots.stream().map(root -> toDtoRecursive(root, childrenByParentId)).toList();
    }

    private NotePageDTO toDtoRecursive(NotePage page, Map<Long, List<NotePage>> childrenByParentId) {
        List<NotePageDTO> children = childrenByParentId.getOrDefault(page.getId(), List.of()).stream()
                .sorted(Comparator.comparing(NotePage::getPosition))
                .map(child -> toDtoRecursive(child, childrenByParentId))
                .toList();
        return toDto(page, children);
    }

    private NotePageDTO toDto(NotePage page, List<NotePageDTO> children) {
        return new NotePageDTO(page.getId(), page.getOwnerId(), page.getTitle(), page.getContent(),
                page.getParentPageId(), page.getPosition(), page.getVisibility(), children);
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
