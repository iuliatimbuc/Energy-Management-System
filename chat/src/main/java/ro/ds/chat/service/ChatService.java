package ro.ds.chat.service;

import org.springframework.stereotype.Service;
import ro.ds.chat.dto.ChatMessage;
import ro.ds.chat.messaging.ChatPublisher;

import java.util.*;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;

@Service
public class ChatService {

    public static final String BOT = "BOT";
    public static final String ADMIN = "ADMIN";

    private static final String FALLBACK =
            "I couldn't find an answer to that. Switch to the 'Admin' tab to talk to an administrator.";

    private final RuleEngine rules;
    private final AiService ai;
    private final ChatPublisher publisher;

    // istoricul conversatiilor, in memorie: userId -> mesaje (ambele canale)
    private final Map<Long, List<ChatMessage>> conversations = new ConcurrentHashMap<>();

    public ChatService(RuleEngine rules, AiService ai, ChatPublisher publisher) {
        this.rules = rules;
        this.ai = ai;
        this.publisher = publisher;
    }

    // mesaj de la client: canalul ADMIN -> doar catre admin;
    // canalul BOT -> raspuns automat (reguli, apoi AI)
    public void fromClient(Long userId, String username, String text, String target) {
        String channel = ADMIN.equalsIgnoreCase(target) ? ADMIN : BOT;
        add(new ChatMessage(userId, username, channel, "CLIENT", username, text, System.currentTimeMillis()));
        if (ADMIN.equals(channel)) return;

        CompletableFuture.runAsync(() -> {
            Optional<String> rule = rules.answer(text);
            if (rule.isPresent()) {
                add(new ChatMessage(userId, username, BOT, "BOT", "Support bot", rule.get(), System.currentTimeMillis()));
                return;
            }
            Optional<String> aiAnswer = ai.answer(text);
            if (aiAnswer.isPresent()) {
                add(new ChatMessage(userId, username, BOT, "AI", "AI assistant", aiAnswer.get(), System.currentTimeMillis()));
            } else {
                add(new ChatMessage(userId, username, BOT, "BOT", "Support bot", FALLBACK, System.currentTimeMillis()));
            }
        });
    }

    public void fromAdmin(Long clientId, String adminName, String text) {
        String clientName = conversations.getOrDefault(clientId, List.of()).stream()
                .map(ChatMessage::username).filter(Objects::nonNull).findFirst().orElse("user " + clientId);
        add(new ChatMessage(clientId, clientName, ADMIN, "ADMIN", adminName, text, System.currentTimeMillis()));
    }

    // clientul primeste ambele canale; frontend-ul le afiseaza in tab-uri separate
    public List<ChatMessage> history(Long userId) {
        return List.copyOf(conversations.getOrDefault(userId, List.of()));
    }

    // adminul vede DOAR conversatiile din canalul ADMIN
    public Map<Long, List<ChatMessage>> allConversations() {
        Map<Long, List<ChatMessage>> copy = new TreeMap<>();
        conversations.forEach((k, v) -> {
            List<ChatMessage> adminOnly;
            synchronized (v) {
                adminOnly = v.stream().filter(m -> ADMIN.equals(m.channel())).toList();
            }
            if (!adminOnly.isEmpty()) copy.put(k, adminOnly);
        });
        return copy;
    }

    private void add(ChatMessage m) {
        conversations.computeIfAbsent(m.userId(), k -> Collections.synchronizedList(new ArrayList<>())).add(m);
        publisher.publish(m);
    }
}