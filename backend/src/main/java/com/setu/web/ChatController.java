package com.setu.web;

import com.fasterxml.jackson.databind.JsonNode;
import com.setu.security.CurrentUser;
import com.setu.service.ChatService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class ChatController {
    private final ChatService chat;

    public ChatController(ChatService chat) {
        this.chat = chat;
    }

    public record ChatReq(@NotBlank @Size(max = 2000) String message, JsonNode history) {}

    @PostMapping("/api/chat")
    public ChatService.ChatResult chat(@Valid @RequestBody ChatReq req) {
        return chat.chat(CurrentUser.get(), req.message(), req.history());
    }
}
