package ro.ds.chat.service;

import com.fasterxml.jackson.databind.JsonNode;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;

import java.util.List;
import java.util.Map;
import java.util.Optional;

/** AI folosit doar cand nicio regula nu se potriveste. gemini = API extern, ollama = model local. */
@Service
public class AiService {

    private static final String SYSTEM_PROMPT = """
            You are a friendly customer support assistant of an Energy Management System web app.
            Clients see their smart devices, the hourly energy consumption chart (kWh) for a chosen day,
            and get real-time alerts when a device exceeds its maximum hourly consumption.
            Only administrators can create/assign devices and change accounts.
            Reply naturally to small talk (greetings, "how are you") and you may also answer
            general questions, not only about the app.
            Answer briefly (max 3 sentences), in the language of the user.""";
    
    private final String provider;
    private final String geminiKey;
    private final String geminiModel;
    private final String ollamaModel;
    private final RestClient gemini = RestClient.create("https://generativelanguage.googleapis.com");
    private final RestClient ollama;

    public AiService(@Value("${ai.provider}") String provider,
                     @Value("${ai.gemini.api-key}") String geminiKey,
                     @Value("${ai.gemini.model}") String geminiModel,
                     @Value("${ai.ollama.url}") String ollamaUrl,
                     @Value("${ai.ollama.model}") String ollamaModel) {
        this.provider = provider;
        this.geminiKey = geminiKey;
        this.geminiModel = geminiModel;
        this.ollamaModel = ollamaModel;
        this.ollama = RestClient.create(ollamaUrl);
    }

    public Optional<String> answer(String question) {
        try {
            return switch (provider) {
                case "gemini" -> geminiKey.isBlank() ? Optional.empty() : askGemini(question);
                case "ollama" -> askOllama(question);
                default -> Optional.empty();
            };
        } catch (Exception e) {
            System.out.println("[AI] error: " + e.getMessage());
            return Optional.empty();
        }
    }

    private Optional<String> askGemini(String question) {
        Map<String, Object> body = Map.of(
                "system_instruction", Map.of("parts", List.of(Map.of("text", SYSTEM_PROMPT))),
                "contents", List.of(Map.of("role", "user", "parts", List.of(Map.of("text", question)))));
        JsonNode res = gemini.post()
                .uri("/v1beta/models/{model}:generateContent", geminiModel)
                .header("x-goog-api-key", geminiKey)
                .contentType(MediaType.APPLICATION_JSON)
                .body(body)
                .retrieve().body(JsonNode.class);
        String text = res == null ? null
                : res.path("candidates").path(0).path("content").path("parts").path(0).path("text").asText(null);
        return Optional.ofNullable(text).map(String::trim).filter(t -> !t.isEmpty());
    }

    private Optional<String> askOllama(String question) {
        Map<String, Object> body = Map.of(
                "model", ollamaModel,
                "stream", false,
                "messages", List.of(
                        Map.of("role", "system", "content", SYSTEM_PROMPT),
                        Map.of("role", "user", "content", question)));
        JsonNode res = ollama.post().uri("/api/chat")
                .contentType(MediaType.APPLICATION_JSON)
                .body(body)
                .retrieve().body(JsonNode.class);
        String text = res == null ? null : res.path("message").path("content").asText(null);
        return Optional.ofNullable(text).map(String::trim).filter(t -> !t.isEmpty());
    }
}