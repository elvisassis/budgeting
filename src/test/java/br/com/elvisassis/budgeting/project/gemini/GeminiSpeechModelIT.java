
package br.com.elvisassis.budgeting.project.gemini;

import org.junit.jupiter.api.Test;
import org.springframework.ai.openai.OpenAiAudioSpeechModel;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.core.io.ClassPathResource;

import java.io.IOException;
import java.nio.file.Files;

@SpringBootTest
public class GeminiSpeechModelIT {

    @Autowired
    GeminiAudioSpeechModel geminiSpeechModel;

    @Autowired
    OpenAiAudioSpeechModel openAiAudioSpeechModel;

    private final String file = "sample-audio.mp3";

    @Test
    public void should_produceAudio_when_textIsProvided() throws IOException {

        var response = geminiSpeechModel.call("teste de geração de arquivo");

        var recording = new ClassPathResource("audio/" + file);

        var tempFile = Files.createTempFile("AUDIO_", ".mp3");
        Files.write(tempFile, response);
        System.out.println("Temp file created at: " + tempFile.toAbsolutePath());

    }
}
