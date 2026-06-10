package br.com.elvisassis.budgeting.project.gemini;

import org.springframework.ai.audio.transcription.*;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.Resource;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestTemplate;

import java.io.IOException;
import java.util.Base64;
import java.util.List;
import java.util.Map;

@Component("geminiTranscriptionModel")
public class GeminiAudioTranscriptionModel implements TranscriptionModel {

    private static final String GEMINI_API_URL = "https://generativelanguage.googleapis.com/v1beta/models/{model}:generateContent?key={apiKey}";

    private final RestTemplate restTemplate;
    private final String apiKey;
    private final GeminiAudioTranscriptionOptions defaultOptions;

    public GeminiAudioTranscriptionModel(RestTemplate restTemplate, @Value("${spring.ai.google.genai.api-key}") String apiKey) {
        this.restTemplate = restTemplate;
        this.apiKey = apiKey;
        this.defaultOptions = GeminiAudioTranscriptionOptions.builder().build();
    }

    @Override
    public AudioTranscriptionResponse call(AudioTranscriptionPrompt prompt) {
        // Resolve options (runtime sobrescreve default)
        GeminiAudioTranscriptionOptions options = resolveOptions(prompt.getOptions());

        // Lê o recurso de áudio
        byte[] audioBytes = readAudioResource(prompt.getInstructions());
        String base64Audio = Base64.getEncoder().encodeToString(audioBytes);
        String mimeType = detectMimeType(prompt.getInstructions());

        // Monta payload para a Gemini API
        Map<String, Object> requestBody = buildRequestBody(base64Audio, mimeType, options);

        // Chama a API
        String url = GEMINI_API_URL
                .replace("{model}", options.getModel())
                .replace("{apiKey}", apiKey);

        ResponseEntity<Map> response = restTemplate.postForEntity(url, requestBody, Map.class);

        // Extrai o texto transcrito
        String transcription = extractTranscription(response.getBody());

        return new AudioTranscriptionResponse(new AudioTranscription(transcription));
    }

    private Map<String, Object> buildRequestBody(
            String base64Audio, String mimeType, GeminiAudioTranscriptionOptions options) {
        
        Map<String, Object> inlineData = Map.of(
                "mimeType", mimeType,
                "data", base64Audio
        );

        Map<String, Object> audioPart = Map.of("inlineData", inlineData);
        Map<String, Object> promptPart = Map.of("text",
                options.getPrompt() + " Idioma: " + options.getLanguage());

        // Google Gemini API expects a list of contents. Each content has a list of parts.
        // The 'role' is optional for single-turn.
        Map<String, Object> content = Map.of(
                "parts", List.of(promptPart, audioPart) // Prompt first, then audio
        );

        return Map.of("contents", List.of(content));
    }

    @SuppressWarnings("unchecked")
    private String extractTranscription(Map responseBody) {
        try {
            List<Map> candidates = (List<Map>) responseBody.get("candidates");
            Map content = (Map) candidates.get(0).get("content");
            List<Map> parts = (List<Map>) content.get("parts");
            return (String) parts.get(0).get("text");
        } catch (Exception e) {
            throw new RuntimeException("Erro ao extrair transcrição do Gemini: " + responseBody, e);
        }
    }

    private byte[] readAudioResource(Resource resource) {
        try {
            return resource.getContentAsByteArray();
        } catch (IOException e) {
            throw new RuntimeException("Falha ao ler recurso de áudio", e);
        }
    }

    private String detectMimeType(Resource resource) {
        String filename = resource.getFilename();
        if (filename == null) return "audio/mpeg";
        return switch (filename.substring(filename.lastIndexOf('.') + 1).toLowerCase()) {
            case "mp3" -> "audio/mpeg";
            case "wav" -> "audio/wav";
            case "ogg" -> "audio/ogg";
            case "flac" -> "audio/flac";
            case "m4a" -> "audio/mp4";
            case "webm" -> "audio/webm";
            default -> "audio/mpeg";
        };
    }

    private GeminiAudioTranscriptionOptions resolveOptions(AudioTranscriptionOptions runtime) {
        if (runtime instanceof GeminiAudioTranscriptionOptions o) return o;
        return defaultOptions;
    }
}
