package com.codementor.service;

import com.codementor.ai.ContextWindowManager;
import com.codementor.ai.OpenAiService;
import com.codementor.config.AppProperties;
import com.codementor.dto.ChatExchangeResponse;
import com.codementor.dto.ChatSendRequest;
import com.codementor.dto.ConversationSummaryResponse;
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
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

@Service
public class ChatService {
    private final ConversationService conversationService;
    private final ConversationRepository conversationRepository;
    private final MessageRepository messageRepository;
    private final UserRepository userRepository;
    private final ContextWindowManager contextWindowManager;
    private final OpenAiService openAiService;
    private final RateLimitService rateLimitService;
    private final ObjectMapper objectMapper;
    private final TransactionTemplate transactionTemplate;
    private final int contextMaxMessages;

    public ChatService(
            ConversationService conversationService,
            ConversationRepository conversationRepository,
            MessageRepository messageRepository,
            UserRepository userRepository,
            ContextWindowManager contextWindowManager,
            OpenAiService openAiService,
            RateLimitService rateLimitService,
            ObjectMapper objectMapper,
            TransactionTemplate transactionTemplate,
            AppProperties properties
    ) {
        this.conversationService = conversationService;
        this.conversationRepository = conversationRepository;
        this.messageRepository = messageRepository;
        this.userRepository = userRepository;
        this.contextWindowManager = contextWindowManager;
        this.openAiService = openAiService;
        this.rateLimitService = rateLimitService;
        this.objectMapper = objectMapper;
        this.transactionTemplate = transactionTemplate;
        this.contextMaxMessages = Math.max(2, properties.ai().contextMaxMessages());
    }

    public ChatExchangeResponse sendMessage(Long userId, ChatSendRequest request) {
        rateLimitService.checkChatLimit(userId);
        String prompt = request.message().trim();

        // Load prior context outside the DB write transaction so the OpenAI call never holds a DB lock.
        Long existingConversationId = request.conversationId();
        List<Message> recentHistory = List.of();
        if (existingConversationId != null) {
            conversationService.findOwnedConversation(userId, existingConversationId);
            recentHistory = messageRepository.findByConversationIdOrderByCreatedAtDescIdDesc(
                    existingConversationId,
                    PageRequest.of(0, contextMaxMessages)
            );
        }

        List<Map<String, String>> inputMessages = new ArrayList<>(
                contextWindowManager.buildInputMessages(recentHistory)
        );
        inputMessages.add(Map.of("role", "user", "content", prompt));

        // Call OpenAI Responses API and validate structured JSON output.
        StructuredTutorResponse tutorResponse = openAiService.generateTutorResponse(inputMessages);
        String serializedAssistantContent = serializeStructuredResponse(tutorResponse);

        // Persist conversation + both messages atomically only after a valid AI response is received.
        return transactionTemplate.execute(status -> {
            Conversation conversation;
            if (existingConversationId != null) {
                conversation = conversationService.findOwnedConversation(userId, existingConversationId);
            } else {
                User user = userRepository.findById(userId)
                        .orElseThrow(() -> new ResourceNotFoundException("User not found."));
                conversation = conversationRepository.save(
                        new Conversation(user, TitleGenerator.fromPrompt(tutorResponse.topic(), prompt))
                );
            }

            boolean shouldAutoTitle = TitleGenerator.DEFAULT_TITLE.equals(conversation.getTitle())
                    && messageRepository.countByConversationId(conversation.getId()) == 0;
            if (shouldAutoTitle) {
                conversation.setTitle(TitleGenerator.fromPrompt(tutorResponse.topic(), prompt));
            }
            conversation.touch();
            conversation = conversationRepository.save(conversation);

            Message userMsg = messageRepository.save(new Message(conversation, MessageRole.USER, prompt));
            Message assistantMsg = messageRepository.save(
                    new Message(conversation, MessageRole.ASSISTANT, serializedAssistantContent)
            );

            return new ChatExchangeResponse(
                    ConversationSummaryResponse.from(conversation),
                    conversationService.toMessageResponse(userMsg),
                    conversationService.toMessageResponse(assistantMsg)
            );
        });
    }

    private String serializeStructuredResponse(StructuredTutorResponse response) {
        try {
            return objectMapper.writeValueAsString(response);
        } catch (JsonProcessingException ex) {
            throw new IllegalStateException("Failed to serialize validated AI response", ex);
        }
    }
}
