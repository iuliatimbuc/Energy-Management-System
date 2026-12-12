package ro.ds.chat.dto;

/**
 * userId  = clientul conversatiei
 * channel = BOT | ADMIN
 * sender  = CLIENT | BOT | AI | ADMIN
 */
public record ChatMessage(Long userId, String username, String channel, String sender, String senderName,
                          String text, long timestamp) {
}