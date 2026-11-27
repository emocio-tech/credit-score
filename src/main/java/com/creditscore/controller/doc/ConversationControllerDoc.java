package com.creditscore.controller.doc;

import com.creditscore.controller.EtatChat;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.ExampleObject;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.parameters.RequestBody;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.web.bind.annotation.PathVariable;

import java.util.Map;

@Tag(name = "Conversation", description = "Manage credit-score advisory conversations with Marie (AI)")
public interface ConversationControllerDoc {

    @Operation(
            summary = "Start a new conversation",
            description = "Creates a new conversation session and returns Marie's opening greeting. No user message is required.",
            responses = {
                    @ApiResponse(
                            responseCode = "200",
                            description = "Conversation started successfully",
                            content = @Content(
                                    mediaType = "application/json",
                                    schema = @Schema(example = "{\"conversationId\": \"uuid\", \"content\": \"Bonjour! Je m'appelle Marie...\"}"))
                    )
            }
    )
    EtatChat start();

    @Operation(
            summary = "Send a message in an existing conversation",
            description = "Sends a user message to Marie and returns her response within the given conversation context.",
            responses = {
                    @ApiResponse(
                            responseCode = "200",
                            description = "Message processed successfully",
                            content = @Content(
                                    mediaType = "application/json",
                                    schema = @Schema(example = "{\"conversationId\": \"uuid\", \"content\": \"Votre score de crédit est...\"}"))
                    ),
                    @ApiResponse(responseCode = "404", description = "Conversation not found")
            }
    )
    EtatChat chat(
            @Parameter(description = "UUID of the conversation returned by /conversations/start", required = true)
            @PathVariable String conversationId,
            @RequestBody(
                    description = "The user's message",
                    required = true,
                    content = @Content(
                            mediaType = "application/json",
                            examples = @ExampleObject(value = "{\"message\": \"Je voudrais connaître mon score de crédit.\"}"))
            )
            MessageRequest request
    );

    /** Corps JSON de POST /conversations/{id}/messages : { "message": "…" }. */
    record MessageRequest(String message) {
    }
}
