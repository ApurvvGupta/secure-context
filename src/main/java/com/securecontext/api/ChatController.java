package com.securecontext.api;

import com.securecontext.data.RequestQuota;
import com.securecontext.history.History;
import java.util.List;
import com.securecontext.chat.ChatService;
import com.securecontext.security.UserIdentity;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;

@RestController
public class ChatController {
    private final ChatService chat;
    private final History history;
    private final RequestQuota quota;

    public ChatController(ChatService chat, History history, RequestQuota quota) {
        this.quota = quota;
        this.history = history;
        this.chat = chat;
    }

    public record Question(@NotBlank @Size(max = 500) String question) {}

    @PostMapping("/api/chat")
    public ChatService.Reply chat(@AuthenticationPrincipal Jwt jwt, @Valid @RequestBody Question body) {
        return chat.ask(caller(jwt), body.question());
    }

    @GetMapping("/api/history")
    public List<History.Turn> history(@AuthenticationPrincipal Jwt jwt) {
        return history.recent(caller(jwt));
    }

    private UserIdentity caller(Jwt jwt) {
        var user = UserIdentity.find(jwt.getSubject()).orElseThrow();
        quota.charge(user);
        return user;
    }
}
