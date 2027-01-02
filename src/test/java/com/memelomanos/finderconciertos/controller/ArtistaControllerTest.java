package com.memelomanos.finderconciertos.controller;

import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.memelomanos.finderconciertos.exception.ArtistaSinSoundCloudException;
import com.memelomanos.finderconciertos.integracion.lastfm.ArtistaSimilar;
import com.memelomanos.finderconciertos.integracion.soundcloud.ArtistaSoundCloud;
import com.memelomanos.finderconciertos.integracion.soundcloud.ArtistaSoundCloud.Origen;
import com.memelomanos.finderconciertos.integracion.soundcloud.ArtistaSoundCloud.PistaSoundCloud;
import com.memelomanos.finderconciertos.security.ConfiguracionSeguridad;
import com.memelomanos.finderconciertos.security.JwtService;
import com.memelomanos.finderconciertos.service.ArtistaService;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.test.web.servlet.MockMvc;

// Sin @WithMockUser a proposito: el endpoint debe ser publico.
@WebMvcTest(ArtistaController.class)
@Import(ConfiguracionSeguridad.class)
@DisplayName("Controlador de Artistas (Capa Web)")
class ArtistaControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private ArtistaService artistaService;

    @MockBean
    private JwtService jwtService;

    @Test
    void consultaSimilaresSinTokenConLimitePredeterminado() throws Exception {
        when(artistaService.obtenerSimilares("AC/DC", 10)).thenReturn(List.of(new ArtistaSimilar("Airbourne", 0.91)));

        mockMvc.perform(get("/api/v1/artistas/similares").param("nombre", "AC/DC"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].nombre").value("Airbourne"))
                .andExpect(jsonPath("$[0].similitud").value(0.91));
    }

    @Test
    void devuelveListaVaciaCuandoNoHaySimilares() throws Exception {
        mockMvc.perform(get("/api/v1/artistas/similares").param("nombre", "Queen").param("limite", "8"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isEmpty());
        verify(artistaService).obtenerSimilares("Queen", 8);
    }

    @Test
    void rechazaLimiteFueraDeRango() throws Exception {
        when(artistaService.obtenerSimilares("Queen", 11))
                .thenThrow(new IllegalArgumentException("El límite debe estar entre 1 y 10"));

        mockMvc.perform(get("/api/v1/artistas/similares").param("nombre", "Queen").param("limite", "11"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.mensaje").value("El límite debe estar entre 1 y 10"));
    }

    @Test
    void rechazaLimiteNoNumerico() throws Exception {
        mockMvc.perform(get("/api/v1/artistas/similares").param("nombre", "Queen").param("limite", "abc"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.mensaje").value("El parámetro 'limite' debe ser un número entero"));
    }

    @Test
    @DisplayName("Regresa el perfil de SoundCloud sin pedir token")
    void obtenerSoundCloud_DebeRetornarOk() throws Exception {
        when(artistaService.obtenerSoundCloud("Bad Bunny")).thenReturn(new ArtistaSoundCloud(
                "Bad Bunny",
                "https://soundcloud.com/badbunny",
                "https://i1.sndcdn.com/avatar.jpg",
                "https://w.soundcloud.com/player/?url=https%3A%2F%2Fsoundcloud.com%2Fbadbunny",
                List.of(new PistaSoundCloud("Pista", "https://soundcloud.com/badbunny/pista", 180000)),
                "api",
                Origen.AUTOMATICO));

        mockMvc.perform(get("/api/v1/artistas/{nombre}/soundcloud", "Bad Bunny"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.perfilUrl").value("https://soundcloud.com/badbunny"))
                .andExpect(jsonPath("$.avatarUrl").value("https://i1.sndcdn.com/avatar.jpg"))
                .andExpect(jsonPath("$.pistas[0].titulo").value("Pista"))
                .andExpect(jsonPath("$.pistas[0].duracionMs").value(180000))
                .andExpect(jsonPath("$.fuente").value("api"))
                .andExpect(jsonPath("$.origen").value("automatico"));
    }

    @Test
    @DisplayName("Responde 404 con el formato de error comun si no hay perfil")
    void obtenerSoundCloud_SinPerfil_DebeRetornarNotFound() throws Exception {
        when(artistaService.obtenerSoundCloud("Nadie"))
                .thenThrow(new ArtistaSinSoundCloudException("No encontramos a Nadie en SoundCloud"));

        mockMvc.perform(get("/api/v1/artistas/Nadie/soundcloud"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.error").value("Not Found"))
                .andExpect(jsonPath("$.mensaje").value("No encontramos a Nadie en SoundCloud"));
    }

    @Test
    @DisplayName("Permite consultar artistas cuyo nombre contiene diagonales")
    void obtenerSoundCloud_ConDiagonal_DebeRetornarOk() throws Exception {
          when(artistaService.obtenerSoundCloud("AC/DC")).thenReturn(new ArtistaSoundCloud(
                 "AC/DC",
                "https://soundcloud.com/acdc",
                "https://i1.sndcdn.com/avatar.jpg",
                 "https://w.soundcloud.com/player/?url=https%3A%2F%2Fsoundcloud.com%2Facdc",
            List.of(),
            "api",
            Origen.AUTOMATICO));

        mockMvc.perform(get("/api/v1/artistas/soundcloud").param("nombre", "AC/DC"))
                 .andExpect(status().isOk())
                 .andExpect(jsonPath("$.artista").value("AC/DC"))
                 .andExpect(jsonPath("$.perfilUrl").value("https://soundcloud.com/acdc"));
}
}
