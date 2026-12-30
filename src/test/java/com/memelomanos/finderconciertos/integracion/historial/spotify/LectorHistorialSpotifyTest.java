
package com.memelomanos.finderconciertos.integracion.historial.spotify;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.InputStream;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class LectorHistorialSpotifyTest {

    private LectorHistorialSpotify lector;

    @BeforeEach
    void setUp() {
        lector = new LectorHistorialSpotify(new ObjectMapper());
    }

    @Test
    void soportaFormatoAntiguoDeSpotify() throws IOException {
        byte[] contenido = cargarFixture(
                "/spotify/StreamingHistory_music_0.json");

        assertThat(lector.soporta(
                "StreamingHistory_music_0.json", contenido)).isTrue();
    }

    @Test
    void soportaFormatoNuevoDeSpotify() throws IOException {
        byte[] contenido = cargarFixture(
                "/spotify/Streaming_History_Audio_2024_0.json");

        assertThat(lector.soporta(
                "Streaming_History_Audio_2024_0.json", contenido)).isTrue();
    }

    @Test
    void cuentaReproduccionesYOmiteCancionesDeMenosDe30Segundos()
            throws IOException {

        byte[] contenido = cargarFixture(
                "/spotify/StreamingHistory_music_0.json");

        Map<String, Integer> resultado = lector.leer(contenido);

        assertThat(resultado)
                .containsEntry("Daft Punk", 2)
                .containsEntry("Radiohead", 1)
                .doesNotContainKey("Artista ignorado");
    }

    @Test
    void cuentaReproduccionDeExactamente30Segundos() throws IOException {
        String json = """
                [
                  {
                    "artistName": "Muse",
                    "msPlayed": 30000
                  }
                ]
                """;

        Map<String, Integer> resultado =
                lector.leer(json.getBytes(java.nio.charset.StandardCharsets.UTF_8));

        assertThat(resultado).containsEntry("Muse", 1);
    }

    @Test
    void omiteRegistrosSinArtista() throws IOException {
        byte[] contenido = cargarFixture(
                "/spotify/Streaming_History_Audio_2024_0.json");

        Map<String, Integer> resultado = lector.leer(contenido);

        assertThat(resultado).doesNotContainKey(null);
    }

    @Test
    void rechazaJsonQueNoEsUnArreglo() {
        byte[] contenido = """
                {"artistName": "Muse"}
                """.getBytes(java.nio.charset.StandardCharsets.UTF_8);

        assertThatThrownBy(() -> lector.leer(contenido))
                .isInstanceOf(IOException.class);
    }

    private byte[] cargarFixture(String ruta) throws IOException {
        try (InputStream input = getClass().getResourceAsStream(ruta)) {
            if (input == null) {
                throw new IOException("No se encontró: " + ruta);
            }
            return input.readAllBytes();
        }
    }
}
