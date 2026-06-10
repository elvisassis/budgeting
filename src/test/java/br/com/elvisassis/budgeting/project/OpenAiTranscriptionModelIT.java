package br.com.elvisassis.budgeting.project;

import com.openai.models.audio.AudioResponseFormat;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.ai.audio.transcription.AudioTranscriptionPrompt;
import org.springframework.ai.openai.OpenAiAudioTranscriptionModel;
import org.springframework.ai.openai.OpenAiAudioTranscriptionOptions;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.core.io.ClassPathResource;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
public class OpenAiTranscriptionModelIT {

    @Autowired
    private OpenAiAudioTranscriptionModel openAiAudioTranscriptionModel;

    @ParameterizedTest
    @CsvSource({
            "audio01.mp3, 20 reais",
            "audio02.mp3, 10 reais",
            "audio03.mp3, 90 reais",
            "audio04.mp3, 200 reais"
    })
    public void should_containsExpectedKeywords_where_audioFilesAreProcessed(String fileName, String expectedKeyword) {
        var recording = new ClassPathResource("audio/" + fileName);
        var prompt = new AudioTranscriptionPrompt(recording);
        var options = OpenAiAudioTranscriptionOptions.builder()
                .model("whisper-1")
                .language("pt")
                .temperature(0.3f)
                .responseFormat(AudioResponseFormat.TEXT)
                .prompt("Transcreva o áudio a seguir com precisão." +
                        "Áudio em português brasileiro.\\\n" +
                        " Áudio contém descrição de gastos financeiros.\\\n" +
                        " As frases geralmente contén: \\\n" +
                        " - um valor em reais (numero + 'reais' \\\n" +
                        " - uma ação (gastei, pagei, comprei \\\n" +
                        " - um local ou estavelicimento (mercado, farmácia, restaurante, loja, etc).")
                .build();

        var response = openAiAudioTranscriptionModel.call(prompt);

        String transcribedText = response.getResult().getOutput();
        assertThat(transcribedText).containsIgnoringCase(expectedKeyword);
        System.out.println("Transcribed: " + transcribedText);
    }
}
