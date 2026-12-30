
package com.memelomanos.finderconciertos.controller;

import com.memelomanos.finderconciertos.security.ConfiguracionSeguridad;
import com.memelomanos.finderconciertos.security.JwtService;
import com.memelomanos.finderconciertos.service.HistorialService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.springframework.mock.web.MockMultipartFile;

import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.authentication;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(HistorialController.class)
@Import(ConfiguracionSeguridad.class)
@DisplayName("Controlador de Historial (Capa Web)")
class HistorialControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private HistorialService historialService;

    @MockBean
    private JwtService jwtService;

    private RequestPostProcessor comoUsuario() {
        return authentication(
                new org.springframework.security.authentication.UsernamePasswordAuthenticationToken(
                        new com.memelomanos.finderconciertos.security.UsuarioAutenticado(
                                7L, "test@correo.com"),
                        null,
                        java.util.List.of(
                                new org.springframework.security.core.authority.SimpleGrantedAuthority(
                                        "ROLE_USER"))));
    }

    @Test
    @DisplayName("Importa el historial de Spotify y devuelve los contadores")
    void importarSpotify_DebeRetornarOk() throws Exception {
        MockMultipartFile archivo = new MockMultipartFile(
                "archivos",
                "StreamingHistory_music_0.json",
                MediaType.APPLICATION_JSON_VALUE,
                """
                [
                  {
                    "artistName": "Muse",
                    "msPlayed": 120000
                  }
                ]
                """.getBytes(java.nio.charset.StandardCharsets.UTF_8));

        when(historialService.importarSpotify(
        org.mockito.ArgumentMatchers.eq(7L),
        org.mockito.ArgumentMatchers.anyList()))
        .thenReturn(new HistorialService.ResultadoImportacion(15, 3));

        mockMvc.perform(multipart("/api/v1/usuarios/me/historial/spotify")
                        .file(archivo)
                        .with(comoUsuario()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.reproduccionesLeidas").value(15))
                .andExpect(jsonPath("$.artistasGuardados").value(3));

        verify(historialService).importarSpotify(
                org.mockito.ArgumentMatchers.eq(7L),
                org.mockito.ArgumentMatchers.anyList());
    }

    @Test
    @DisplayName("Rechaza la importación cuando no hay autenticación")
    void importarSpotify_SinAutenticacion_DebeRetornar401() throws Exception {
        MockMultipartFile archivo = new MockMultipartFile(
                "archivos",
                "StreamingHistory_music_0.json",
                MediaType.APPLICATION_JSON_VALUE,
                "[]".getBytes(java.nio.charset.StandardCharsets.UTF_8));

        mockMvc.perform(multipart("/api/v1/usuarios/me/historial/spotify")
                        .file(archivo))
                .andExpect(status().isUnauthorized());
    }
}
