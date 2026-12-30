package com.codementor.service;

import com.codementor.dto.ConversationSummaryResponse;
import com.codementor.dto.MessageResponse;
import com.codementor.dto.PageResponse;
import com.codementor.dto.StructuredTutorResponse;
import com.codementor.entity.Conversation;
import com.codementor.entity.Message;
import com.codementor.entity.MessageRole;
import com.codementor.entity.User;
import com.codementor.exception.ResourceNotFoundException;
import com.codementor.repository.ConversationRepository;
import com.codementor.repository.MessageRepository;
import com.codementor.repository.UserRepository;
import com.codementor.util.TitleGenerator;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ConversationService {
    private static final int MAX_PAGE_SIZE = 100;

    private final ConversationRepository conversationRepository;
    private final MessageRepository messageRepository;
    private final UserRepository userRepository;
    private final ObjectMapper objectMapper;

    public ConversationService(
            ConversationRepository conversationRepository,
            MessageRepository messageRepository,
            UserRepository userRepository,
            ObjectMapper objectMapper
    ) {
        this.conversationRepository = conversationRepository;
        this.messageRepository = messageRepository;
        this.userRepository = userRepository;
        this.objectMapper = objectMapper;
    }

    @Transactional(readOnly = true)
    public PageResponse<ConversationSummaryResponse> listConversations(Long userId, int page, int size) {
        Pageable pageable = PageRequest.of(Math.max(0, page), clampSize(size, 20));
        Page<ConversationSummaryResponse> result = conversationRepository
                .findByUserIdOrderByUpdatedAtDesc(userId, pageable)
                .map(ConversationSummaryResponse::from);
        return PageResponse.from(result);
    }

    @Transactional
    public ConversationSummaryResponse createConversation(Long userId, String requestedTitle) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found."));
        String title = (requestedTitle != null && !requestedTitle.isBlank())
                ? requestedTitle.trim()
                : TitleGenerator.DEFAULT_TITLE;
        Conversation saved = conversationRepository.save(new Conversation(user, title));
        return ConversationSummaryResponse.from(saved);
    }

    @Transactional(readOnly = true)
    public ConversationSummaryResponse getConversation(Long userId, Long conversationId) {
        return ConversationSummaryResponse.from(findOwnedConversation(userId, conversationId));
    }

    @Transactional
    public ConversationSummaryResponse renameConversation(Long userId, Long conversationId, String newTitle) {
        Conversation conversation = findOwnedConversation(userId, conversationId);
        conversation.setTitle(newTitle.trim());
        conversation.touch();
        return ConversationSummaryResponse.from(conversationRepository.save(conversation));
    }

    @Transactional
    public void deleteConversation(Long userId, Long conversationId) {
        Conversation conversation = findOwnedConversation(userId, conversationId);
        conversationRepository.delete(conversation);
    }

    @Transactional(readOnly = true)
    public PageResponse<MessageResponse> getMessages(Long userId, Long conversationId, int page, int size) {
        findOwnedConversation(userId, conversationId);
        Pageable pageable = PageRequest.of(Math.max(0, page), clampSize(size, 50));
        Page<MessageResponse> result = messageRepository
                .findByConversationIdOrderByCreatedAtAscIdAsc(conversationId, pageable)
                .map(this::toMessageResponse);
        return PageResponse.from(result);
    }

    public Conversation findOwnedConversation(Long userId, Long conversationId) {
        return conversationRepository.findByIdAndUserId(conversationId, userId)
                .orElseThrow(() -> new ResourceNotFoundException("Conversation not found."));
    }

    public MessageResponse toMessageResponse(Message message) {
        StructuredTutorResponse structured = null;
        if (message.getRole() == MessageRole.ASSISTANT) {
            try {
                structured = objectMapper.readValue(message.getContent(), StructuredTutorResponse.class);
            } catch (Exception ignored) {
                structured = null;
            }
        }
        return new MessageResponse(
                message.getId(),
                message.getConversation().getId(),
                message.getRole().name(),
                message.getContent(),
                structured,
                message.getCreatedAt()
        );
    }

    private int clampSize(int size, int defaultSize) {
        if (size <= 0) {
            return defaultSize;
        }
        return Math.min(size, MAX_PAGE_SIZE);
    }
}
