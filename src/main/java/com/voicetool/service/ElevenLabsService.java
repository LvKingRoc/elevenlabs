package com.voicetool.service;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.Base64;
import java.util.Map;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

@Service
public class ElevenLabsService {

    private static final String BASE_URL = "https://api.elevenlabs.io/v1";
    private final HttpClient httpClient = HttpClient.newHttpClient();

    @Value("${elevenlabs.api-key:}")
    private String platformKey;

    public String getPlatformKey() {
        return platformKey;
    }

    public boolean hasPlatformKey() {
        return platformKey != null && !platformKey.isBlank();
    }

    public String resolveKey(String customKey) {
        if (customKey != null && !customKey.isBlank()) {
            return customKey;
        }
        return platformKey;
    }

    public String fetchVoices(String apiKey) throws IOException, InterruptedException {
        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(BASE_URL + "/voices"))
                .header("xi-api-key", apiKey)
                .GET()
                .build();

        HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
        if (response.statusCode() != 200) {
            throw new IOException("ElevenLabs voices error: " + response.body());
        }
        return response.body();
    }

    public String textToSpeechBase64(String apiKey, String voiceId, String text,
                                      double stability, double similarityBoost, double style)
            throws IOException, InterruptedException {

        String jsonBody = """
                {
                  "text": %s,
                  "model_id": "eleven_multilingual_v2",
                  "voice_settings": {
                    "stability": %s,
                    "similarity_boost": %s,
                    "style": %s,
                    "use_speaker_boost": true
                  }
                }
                """.formatted(escapeJson(text), stability, similarityBoost, style);

        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(BASE_URL + "/text-to-speech/" + voiceId))
                .header("Content-Type", "application/json")
                .header("xi-api-key", apiKey)
                .POST(HttpRequest.BodyPublishers.ofString(jsonBody))
                .build();

        HttpResponse<byte[]> response = httpClient.send(request, HttpResponse.BodyHandlers.ofByteArray());
        if (response.statusCode() != 200) {
            throw new IOException("ElevenLabs TTS error: " + new String(response.body()));
        }
        return Base64.getEncoder().encodeToString(response.body());
    }

    private String escapeJson(String text) {
        return "\"" + text.replace("\\", "\\\\")
                         .replace("\"", "\\\"")
                         .replace("\n", "\\n")
                         .replace("\r", "\\r")
                         .replace("\t", "\\t") + "\"";
    }
}
