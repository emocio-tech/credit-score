package com.creditscore.controller;

import com.creditscore.controller.doc.ConversationControllerDoc;
import com.creditscore.service.ConversationService;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Routes du chat : la logique est dans {@link ConversationService}. */
@RestController
@RequestMapping("/api")
public class ConversationController implements ConversationControllerDoc {

    private final ConversationService conversationService;

    public ConversationController(ConversationService conversationService) {
        this.conversationService = conversationService;
    }

    @PostMapping("/conversations/start")
    public EtatChat start() {
        return conversationService.demarrer();
    }

    @PostMapping("/conversations/{conversationId}/messages")
    public EtatChat chat(@PathVariable String conversationId, @RequestBody MessageRequest request) {
        return conversationService.repondre(conversationId, request.message());
    }
}
