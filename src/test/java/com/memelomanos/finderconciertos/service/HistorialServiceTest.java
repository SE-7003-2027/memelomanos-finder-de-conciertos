package com.memelomanos.finderconciertos.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.memelomanos.finderconciertos.integracion.historial.LectorHistorialCsv;
import com.memelomanos.finderconciertos.integracion.historial.LectorHistorialYouTube;
import com.memelomanos.finderconciertos.integracion.historial.spotify.LectorHistorialSpotify;
import com.memelomanos.finderconciertos.model.ArtistaUsuario;
import com.memelomanos.finderconciertos.model.OrigenArtista;
import com.memelomanos.finderconciertos.repository.ArtistaUsuarioRepository;


import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.io.InputStream;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

@DisplayName("Servicio de importaciÃ³n de historial de Spotify")
class HistorialServiceTest {

    private ArtistaUsuarioRepository repository;
    private HistorialService servicio;

    @BeforeEach
    void setUp() {
        repository = mock(ArtistaUsuarioRepository.class);

        servicio = new HistorialService(repository, new LectorHistorialSpotify(new ObjectMapper()),
                new LectorHistorialYouTube(), new LectorHistorialCsv());
    }

    @Test
    @DisplayName("Importa ambos formatos y combina las reproducciones de los artistas")
    void importarSpotify_CombinaAmbosFormatos() throws IOException {
        MultipartFile antiguo = cargarFixture(
                "StreamingHistory_music_0.json");
        MultipartFile nuevo = cargarFixture(
                "Streaming_History_Audio_2024_0.json");

        HistorialService.ResultadoImportacion resultado =
                servicio.importarSpotify(7L, List.of(antiguo, nuevo));

        assertThat(resultado.reproduccionesLeidas()).isEqualTo(6);
        assertThat(resultado.artistasGuardados()).isEqualTo(3);

        verify(repository).deleteByUsuarioIdAndOrigen(
                7L, OrigenArtista.SPOTIFY);
        verify(repository).saveAll(any(Iterable.class));
    }


    @Test
    @DisplayName("Solo reemplaza artistas de Spotify y conserva las demÃ¡s fuentes")
    void importarSpotify_NoEliminaOtrasFuentes() throws IOException {
        MultipartFile archivo = cargarFixture(
                "StreamingHistory_music_0.json");

        servicio.importarSpotify(7L, List.of(archivo));

        verify(repository).deleteByUsuarioIdAndOrigen(
                7L, OrigenArtista.SPOTIFY);

        verify(repository, never()).deleteByUsuarioIdAndOrigen(
                7L, OrigenArtista.MANUAL);

        verify(repository, never()).deleteByUsuarioIdAndOrigen(
                7L, OrigenArtista.YOUTUBE);

        verify(repository, never()).deleteByUsuarioIdAndOrigen(
                7L, OrigenArtista.CSV);
    }

    @Test
    @DisplayName("Rechaza formatos desconocidos sin borrar los artistas anteriores")
    void importarSpotify_FormatoDesconocido_NoBorraRegistros()
            throws IOException {

        MultipartFile archivo = new MockMultipartFile(
                "archivos",
                "archivo-desconocido.json",
                "application/json",
                """
                [{"nombre": "Muse"}]
                """.getBytes(java.nio.charset.StandardCharsets.UTF_8));

        assertThatThrownBy(() ->
                servicio.importarSpotify(7L, List.of(archivo)))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("formato de historial compatible");

        verify(repository, never()).deleteByUsuarioIdAndOrigen(
                7L, OrigenArtista.SPOTIFY);
        verify(repository, never()).saveAll(any(Iterable.class));
    }


     @Test
     @DisplayName("Rechaza campos inválidos sin borrar la importación anterior")
        void importarSpotify_CamposInvalidos_NoBorraRegistrosAnteriores() {
         String json = """
            [
              {
                "artistName": null,
                "msPlayed": "invalido"
              }
            ]
            """;

         MultipartFile archivo = new MockMultipartFile(
            "archivos",
            "StreamingHistory_music_0.json",
            "application/json",
            json.getBytes(java.nio.charset.StandardCharsets.UTF_8));

        assertThatThrownBy(() ->
            servicio.importarSpotify(7L, List.of(archivo)))
            .isInstanceOf(IllegalArgumentException.class);

         verify(repository, never()).deleteByUsuarioIdAndOrigen(
            7L, OrigenArtista.SPOTIFY);
        verify(repository, never()).saveAll(any(Iterable.class));
    }


    @Test
    @DisplayName("Rechaza una importaciÃ³n sin archivos")
    void importarSpotify_SinArchivos_LanzaExcepcion() {
        assertThatThrownBy(() ->
                servicio.importarSpotify(7L, List.of()))
                .isInstanceOf(IllegalArgumentException.class);

        verify(repository, never()).deleteByUsuarioIdAndOrigen(
                7L, OrigenArtista.SPOTIFY);
    }


    @Test
    @DisplayName("Guarda como mÃ¡ximo los 50 artistas con mÃ¡s reproducciones")
    void importarSpotify_LimitaArtistasGuardadosA50() {
         StringBuilder json = new StringBuilder("[");

         for (int i = 1; i <= 60; i++) {
            if (i > 1) {
                json.append(",");
            }

        json.append("""
                {
                  "artistName": "Artista %d",
                  "msPlayed": 60000
                }
                """.formatted(i));
    }

    json.append("]");

    MultipartFile archivo = new MockMultipartFile(
            "archivos",
            "StreamingHistory_music_0.json",
            "application/json",
            json.toString().getBytes(java.nio.charset.StandardCharsets.UTF_8));

    servicio.importarSpotify(7L, List.of(archivo));

    org.mockito.ArgumentCaptor<Iterable<ArtistaUsuario>> captor =
            org.mockito.ArgumentCaptor.forClass(Iterable.class);

    verify(repository).saveAll(captor.capture());

    List<ArtistaUsuario> guardados = new java.util.ArrayList<>();
    captor.getValue().forEach(guardados::add);

    assertThat(guardados).hasSize(50);
    assertThat(guardados)
            .allMatch(artista -> artista.getOrigen() == OrigenArtista.SPOTIFY);
    }


    private MultipartFile cargarFixture(String nombre) throws IOException {
        String ruta = "/spotify/" + nombre;

        try (InputStream input = getClass().getResourceAsStream(ruta)) {
            if (input == null) {
                throw new IOException("No se encontrÃ³: " + ruta);
            }

            return new MockMultipartFile(
                    "archivos",
                    nombre,
                    "application/json",
                    input.readAllBytes());
        }
    }
}
