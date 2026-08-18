package zw.co.clins.controller;

import zw.co.clins.dto.ChannelRequest;
import zw.co.clins.dto.MessageRequest;
import zw.co.clins.entity.ChatChannel;
import zw.co.clins.entity.ChatMessage;
import zw.co.clins.security.UserPrincipal;
import zw.co.clins.service.ChatService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * Team Chat. Messages are posted over REST (persisted + broadcast to STOMP
 * subscribers at /topic/channels/{id}); clients can also just poll the history
 * endpoint if not using WebSocket.
 */
@RestController
@RequestMapping("/api/chat")
public class ChatController {

    private final ChatService chatService;

    public ChatController(ChatService chatService) {
        this.chatService = chatService;
    }

    @GetMapping("/channels")
    public List<ChatChannel> channels() {
        return chatService.listChannels();
    }

    @PostMapping("/channels")
    public ResponseEntity<ChatChannel> createChannel(@Valid @RequestBody ChannelRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(chatService.createChannel(request));
    }

    @GetMapping("/channels/{id}/messages")
    public List<ChatMessage> messages(@PathVariable Long id,
                                      @RequestParam(defaultValue = "50") int limit) {
        return chatService.messages(id, limit);
    }

    @PostMapping("/channels/{id}/messages")
    public ChatMessage post(@PathVariable Long id,
                            @AuthenticationPrincipal UserPrincipal principal,
                            @Valid @RequestBody MessageRequest request) {
        return chatService.postMessage(id, principal, request);
    }
}
