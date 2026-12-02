package com.upbunify.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;
import tools.jackson.databind.JsonNode;

import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;

/**
 * Rezumate și cenzurare cu un model AI.
 * <p>
 * Implicit e dezactivat ({@code app.ai.provider=none}): rezumatul lipsește, iar textul rămâne
 * neschimbat (filtrul regex din {@link FastContentFilterService} rulează oricum).
 * Integrarea cu Gemini rămâne doar până la Faza 6, când e înlocuită de Ollama.
 */
@Service
public class AiService {

    private static final Logger LOGGER = LoggerFactory.getLogger(AiService.class);
    private static final String GEMINI_URL =
            "https://generativelanguage.googleapis.com/v1beta/models/gemini-3.5-flash-lite:generateContent";

    // Fără timeout, un Gemini blocat ține la nesfârșit cererea și conexiunea ei la baza de date.
    // La timeout, apelurile de mai jos cad pe ramura de eroare: fără rezumat, text necenzurat de AI.
    private final RestClient restClient = RestClient.builder().requestFactory(timeouts()).build();

    @Value("${app.ai.provider:none}")
    private String provider;

    @Value("${gemini.api.key:}")
    private String apiKey;

    /** True doar dacă AI-ul e activat și are cheie. */
    public boolean isEnabled() {
        return "gemini".equalsIgnoreCase(provider) && apiKey != null && !apiKey.isBlank();
    }

    /**
     * @return rezumatul într-o propoziție, sau {@code null} dacă AI-ul e dezactivat ori a eșuat
     */
    public CompletableFuture<String> generateSummary(String title, String content) {
        if (!isEnabled()) {
            return CompletableFuture.completedFuture(null);
        }
        try {
            String prompt = "Summarize the following forum post in one single, short sentence. " +
                    "Do not use formatting. Title: " + title + "Content: " + content;

            String summary = callGemini(Map.of(
                    "contents", List.of(Map.of("parts", List.of(Map.of("text", prompt))))
            ));
            if (summary == null) {
                LOGGER.warn("AI summary not available");
            }
            return CompletableFuture.completedFuture(summary);
        } catch (Exception e) {
            LOGGER.error("Error generating AI summary: {}", e.getMessage());
            return CompletableFuture.completedFuture(null);
        }
    }

    /**
     * @return textul cenzurat, sau textul original dacă AI-ul e dezactivat ori a eșuat
     */
    public CompletableFuture<String> censorText(String text) {
        if (text == null || text.isBlank() || !isEnabled()) {
            return CompletableFuture.completedFuture(text);
        }

        try {
            String prompt = """
                    You are an advanced multilingual content moderation engine.
                    Replace EVERY profanity, slur, insult, vulgarity, or sexually explicit term in ANY language with asterisks (*).

                    STRICT RULES:
                    1. EXACT CHARACTER MATCHING: For every censored word, replace each character with exactly ONE asterisk (*) so the number of asterisks matches the exact length of the original word (e.g., a 4-letter word becomes '****', a 5-letter word becomes '*****', 'muie' becomes '****', 'fuck' becomes '****', 'asshole' becomes '*******').
                    2. Detect and censor obfuscated words and LEETSPEAK (e.g. '@$$hole' -> '*******', 'm!erd@' -> '******', 'p3nd3j0' -> '*******', 'c@zz0' -> '*****').
                    3. Detect and censor spaced-out bad words (e.g. 'f u c k' -> '*******' or '****', 'm.u.i.e' -> '*******').
                    4. Detect and censor elongated bad words (e.g. 'c@caaaat' -> '********').
                    5. Identify and replace EVERY profanity, insult, or vulgar token even when repeated or glued together without spaces (e.g., 'FUCKFUCKFUCKMUIEMUIE' -> '********************', 'fuckshit' -> '********'). Scan for SUBSTRINGS and CONCATENATED/COMPOUND bad words. Replace each character of the offensive substring/sequence with an asterisk (*) matching its length.
                    6. Keep all clean words, legitimate punctuation, and casing intact.
                    7. Return STRICTLY the processed text. Do NOT add notes, explanations, quotes, or markdown.

                    Text: """ + text;

            String censoredText = callGemini(Map.of(
                    "contents", List.of(Map.of("parts", List.of(Map.of("text", prompt)))),
                    "safetySettings", List.of(
                            Map.of("category", "HARM_CATEGORY_HARASSMENT", "threshold", "BLOCK_NONE"),
                            Map.of("category", "HARM_CATEGORY_HATE_SPEECH", "threshold", "BLOCK_NONE"),
                            Map.of("category", "HARM_CATEGORY_SEXUALLY_EXPLICIT", "threshold", "BLOCK_NONE"),
                            Map.of("category", "HARM_CATEGORY_DANGEROUS_CONTENT", "threshold", "BLOCK_NONE")
                    )
            ));

            if (censoredText == null) {
                LOGGER.warn("Text censorship returned an empty response; keeping the original text");
                return CompletableFuture.completedFuture(text);
            }
            return CompletableFuture.completedFuture(censoredText);
        } catch (Exception e) {
            LOGGER.error("Error censoring text: {}", e.getMessage());
            return CompletableFuture.completedFuture(text);
        }
    }

    /** Trimite cererea la Gemini (cheia în header, nu în URL) și întoarce primul text din răspuns. */
    private String callGemini(Map<String, Object> requestBody) {
        JsonNode response = restClient.post()
                .uri(GEMINI_URL)
                .header("x-goog-api-key", apiKey)
                .contentType(MediaType.APPLICATION_JSON)
                .body(requestBody)
                .retrieve()
                .body(JsonNode.class);

        if (response == null || !response.has("candidates")) {
            return null;
        }
        return response.get("candidates").get(0)
                .get("content").get("parts").get(0)
                .get("text").asText().trim();
    }

    private static SimpleClientHttpRequestFactory timeouts() {
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(Duration.ofSeconds(2));
        factory.setReadTimeout(Duration.ofSeconds(10));
        return factory;
    }
}
