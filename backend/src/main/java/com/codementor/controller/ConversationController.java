package com.codementor.controller;

import com.codementor.dto.*;
import com.codementor.security.AuthenticatedUser;
import com.codementor.service.ConversationService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/conversations")
public class ConversationController {
    private final ConversationService conversationService;

    public ConversationController(ConversationService conversationService) {
        this.conversationService = conversationService;
    }

    @GetMapping
    public ResponseEntity<PageResponse<ConversationSummaryResponse>> list(
            @AuthenticationPrincipal AuthenticatedUser principal,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size
    ) {
        return ResponseEntity.ok(conversationService.listConversations(principal.getId(), page, size));
    }

    @PostMapping
    public ResponseEntity<ConversationSummaryResponse> create(
            @AuthenticationPrincipal AuthenticatedUser principal,
            @Valid @RequestBody(required = false) CreateConversationRequest request
    ) {
        String title = request != null ? request.title() : null;
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(conversationService.createConversation(principal.getId(), title));
    }

    @GetMapping("/{id}")
    public ResponseEntity<ConversationSummaryResponse> get(
            @AuthenticationPrincipal AuthenticatedUser principal,
            @PathVariable Long id
    ) {
        return ResponseEntity.ok(conversationService.getConversation(principal.getId(), id));
    }

    @PatchMapping("/{id}")
    public ResponseEntity<ConversationSummaryResponse> rename(
            @AuthenticationPrincipal AuthenticatedUser principal,
            @PathVariable Long id,
            @Valid @RequestBody RenameConversationRequest request
    ) {
        return ResponseEntity.ok(conversationService.renameConversation(principal.getId(), id, request.title()));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(
            @AuthenticationPrincipal AuthenticatedUser principal,
            @PathVariable Long id
    ) {
        conversationService.deleteConversation(principal.getId(), id);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/{id}/messages")
    public ResponseEntity<PageResponse<MessageResponse>> messages(
            @AuthenticationPrincipal AuthenticatedUser principal,
            @PathVariable Long id,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "50") int size
    ) {
        return ResponseEntity.ok(conversationService.getMessages(principal.getId(), id, page, size));
    }
}
