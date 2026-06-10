package br.com.elvisassis.budgeting.project.gemini;

import com.google.auth.oauth2.GoogleCredentials;
import com.google.auth.oauth2.ServiceAccountCredentials;
import java.io.FileInputStream;
import java.util.logging.Logger;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestTemplate;

import java.io.IOException;
import java.util.Base64;
import java.util.Map;

@Component("geminiAudioSpeechModel")
public class GeminiAudioSpeechModel {

    private final RestTemplate restTemplate;
    private final GoogleCredentials credentials;

    public GeminiAudioSpeechModel(RestTemplate restTemplate) throws IOException {
        this.restTemplate = restTemplate;

        // Tenta carregar credenciais a partir de GOOGLE_APPLICATION_CREDENTIALS
        String credPath = System.getenv("GOOGLE_APPLICATION_CREDENTIALS");
        GoogleCredentials baseCredentials;
        if (credPath != null && !credPath.isBlank()) {
            try (FileInputStream fis = new FileInputStream(credPath)) {
                baseCredentials = GoogleCredentials.fromStream(fis)
                        .createScoped("https://www.googleapis.com/auth/cloud-platform");
            }
        } else {
            // Fallback para ADC no ambiente (gcloud, metadata server, etc.)
            baseCredentials = GoogleCredentials.getApplicationDefault()
                    .createScoped("https://www.googleapis.com/auth/cloud-platform");
        }

        // Determina o quota project id: primeiro verifica variável de ambiente QUOTA_PROJECT_ID,
        // senão tenta extrair do ServiceAccountCredentials se possível.
        String quotaProjectId = System.getenv("QUOTA_PROJECT_ID");
        if (quotaProjectId == null || quotaProjectId.isBlank()) {
            if (baseCredentials instanceof ServiceAccountCredentials sac) {
                quotaProjectId = sac.getProjectId();
            }
        }

        if (quotaProjectId != null && !quotaProjectId.isBlank()) {
            this.credentials = baseCredentials.createWithQuotaProject(quotaProjectId);
        } else {
            // Se não conseguir determinar quota project, usa as credenciais sem quota project
            // e loga instruções para o usuário.
            Logger.getLogger(getClass().getName()).warning(
                    "Quota project not set. Please set QUOTA_PROJECT_ID or run: gcloud auth application-default set-quota-project <PROJECT_ID>"
            );
            this.credentials = baseCredentials;
        }
    }

    /**
     * Synthesizes speech (MP3 bytes) from the provided text using Google Cloud Text-to-Speech API.
     * Uses Bearer token authentication via Application Default Credentials.
     *
     * @param text        the input text to synthesize
     * @param voiceName   the voice name (e.g., "pt-BR-Neural2-A" for Portuguese Brazil)
     * @param audioFormat desired audio format, e.g. "MP3" or "LINEAR16"
     * @return raw audio bytes (decoded from base64) or throws RuntimeException on error
     */
    public byte[] synthesize(String text, String voiceName, String audioFormat) {
        String endpoint = "https://texttospeech.googleapis.com/v1/text:synthesize";

        // Build request according to Google Cloud Text-to-Speech API spec
        Map<String, Object> input = Map.of("text", text);

        Map<String, Object> voice = Map.of(
                "languageCode", "pt-BR",
                "name", voiceName == null ? "pt-BR-Neural2-A" : voiceName
        );

        Map<String, Object> audioConfig = Map.of(
                "audioEncoding", audioFormat == null ? "MP3" : audioFormat
        );

        Map<String, Object> requestBody = Map.of(
                "input", input,
                "voice", voice,
                "audioConfig", audioConfig
        );

        try {
            // Refrescar credenciais se expiradas
            credentials.refreshIfExpired();
            String accessToken = credentials.getAccessToken().getTokenValue();

            // Preparar headers com Bearer token
            HttpHeaders headers = new HttpHeaders();
            headers.setContentType(MediaType.APPLICATION_JSON);
            headers.setBearerAuth(accessToken);

            // Fazer requisição
            HttpEntity<Map<String, Object>> entity = new HttpEntity<>(requestBody, headers);
            ResponseEntity<Map<String, Object>> response = restTemplate.postForEntity(
                    endpoint,
                    entity,
                    (Class) Map.class
            );

            // Extrair e decodificar áudio
            Map<String, Object> body = response.getBody();
            if (body == null) {
                throw new RuntimeException("Empty response from Google Cloud TTS endpoint");
            }

            Object audioContent = body.get("audioContent");
            if (audioContent == null) {
                throw new RuntimeException("Missing audioContent in response: " + body);
            }

            if (!(audioContent instanceof String)) {
                throw new RuntimeException("audioContent is not a string: " + audioContent.getClass());
            }

            return Base64.getDecoder().decode((String) audioContent);

        } catch (IllegalArgumentException e) {
            throw new RuntimeException("Failed to decode base64 audio content", e);
        } catch (Exception e) {
            throw new RuntimeException("Error calling Google Cloud Text-to-Speech API: " + e.getMessage(), e);
        }
    }

    /**
     * Convenience overload to match OpenAiAudioSpeechModel behavior: given a text prompt
     * return raw audio bytes (MP3) using default Brazilian Portuguese voice.
     */
    public byte[] call(String promptText) {
        return synthesize(promptText, "pt-BR-Neural2-A", "MP3");
    }
}