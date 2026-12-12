package ro.ds.chat.dto;

/** target = BOT (reguli, apoi AI) sau ADMIN */
public record SendMessageRequest(String text, String target) {
}