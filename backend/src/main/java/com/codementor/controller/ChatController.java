package com.codementor.controller;

import com.codementor.dto.ChatExchangeResponse;
import com.codementor.dto.ChatSendRequest;
import com.codementor.security.AuthenticatedUser;
import com.codementor.service.ChatService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/chat")
public class ChatController {
    private final ChatService chatService;

    public ChatController(ChatService chatService) {
        this.chatService = chatService;
    }

    @PostMapping
    public ResponseEntity<ChatExchangeResponse> send(
            @AuthenticationPrincipal AuthenticatedUser principal,
            @Valid @RequestBody ChatSendRequest request
    ) {
        return ResponseEntity.ok(chatService.sendMessage(principal.getId(), request));
    }
}
