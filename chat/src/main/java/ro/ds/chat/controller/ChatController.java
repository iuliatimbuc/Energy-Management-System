package ro.ds.chat.controller;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import ro.ds.chat.dto.ChatMessage;
import ro.ds.chat.dto.ReplyRequest;
import ro.ds.chat.dto.SendMessageRequest;
import ro.ds.chat.service.ChatService;

import java.util.List;
import java.util.Map;

// identitatea userului vine din headerele puse de gateway dupa validarea JWT
@RestController
@RequestMapping("/chat")
public class ChatController {

    private final ChatService service;

    public ChatController(ChatService service) {
        this.service = service;
    }

    @PostMapping("/messages")
    public ResponseEntity<Void> send(@RequestHeader("X-User-Id") Long userId,
                                     @RequestHeader(value = "X-Username", required = false) String username,
                                     @RequestBody SendMessageRequest req) {
        if (req.text() == null || req.text().isBlank()) return ResponseEntity.badRequest().build();
        service.fromClient(userId, username != null ? username : "user " + userId, req.text().trim(), req.target());
        return ResponseEntity.status(HttpStatus.ACCEPTED).build();
    }

    @GetMapping("/history")
    public List<ChatMessage> history(@RequestHeader("X-User-Id") Long userId) {
        return service.history(userId);
    }

    @GetMapping("/admin/conversations")
    public ResponseEntity<Map<Long, List<ChatMessage>>> conversations(@RequestHeader("X-User-Role") String role) {
        if (!"ADMIN".equals(role)) return ResponseEntity.status(HttpStatus.FORBIDDEN).build();
        return ResponseEntity.ok(service.allConversations());
    }

    @PostMapping("/admin/reply/{userId}")
    public ResponseEntity<Void> reply(@RequestHeader("X-User-Role") String role,
                                      @RequestHeader(value = "X-Username", required = false) String adminName,
                                      @PathVariable Long userId,
                                      @RequestBody ReplyRequest req) {
        if (!"ADMIN".equals(role)) return ResponseEntity.status(HttpStatus.FORBIDDEN).build();
        if (req.text() == null || req.text().isBlank()) return ResponseEntity.badRequest().build();
        service.fromAdmin(userId, adminName != null ? adminName : "Admin", req.text().trim());
        return ResponseEntity.status(HttpStatus.ACCEPTED).build();
    }
}