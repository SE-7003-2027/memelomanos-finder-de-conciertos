package com.memelomanos.finderconciertos.integracion.historial;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.core.io.ClassPathResource;

class LectorHistorialYouTubeTest {
    private final LectorHistorialYouTube lector = new LectorHistorialYouTube();

    @Test
    void cuentaSoloLaMusicaDelHistorialYQuitaElSufijoTopic() throws Exception {
        var archivo = new ClassPathResource("historial/watch-history.json").getContentAsByteArray();
        assertThat(lector.soporta("historial de reproducciones.json", archivo)).isTrue();
        assertThat(lector.leer(archivo)).isEqualTo(Map.of("J. Cole", 1, "RauwAlejandroVEVO", 2, "ROSÉ", 1));
    }

    @ParameterizedTest
    @ValueSource(strings = {"{}", "[{}]"})
    void rechazaUnHistorialConFormatoIncorrecto(String json) {
        var archivo = json.getBytes(StandardCharsets.UTF_8);
        assertThatThrownBy(() -> lector.leer(archivo)).isInstanceOf(IOException.class)
                .hasMessageContaining("YouTube");
    }

    @Test
    void noReconoceUnArchivoDeSpotify() {
        byte[] archivo = "[{\"artistName\":\"Prueba\",\"msPlayed\":60000}]".getBytes(StandardCharsets.UTF_8);
        assertThat(lector.soporta("StreamingHistory_music_0.json", archivo)).isFalse();
    }

    @Test
    void rechazaUnJsonIncompleto() {
        byte[] archivo = "[".getBytes(StandardCharsets.UTF_8);
        assertThatThrownBy(() -> lector.leer(archivo)).isInstanceOf(IOException.class);
    }
}
