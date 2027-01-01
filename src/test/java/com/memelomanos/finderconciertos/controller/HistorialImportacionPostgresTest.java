package com.memelomanos.finderconciertos.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.memelomanos.finderconciertos.model.ArtistaUsuario;
import com.memelomanos.finderconciertos.model.OrigenArtista;
import com.memelomanos.finderconciertos.repository.ArtistaUsuarioRepository;
import com.memelomanos.finderconciertos.repository.UsuarioRepository;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.core.io.ClassPathResource;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@EnabledIfEnvironmentVariable(named = "DB_URL", matches = ".+")
class HistorialImportacionPostgresTest {
    private static final String API = "/api/v1";

    @Autowired private MockMvc mvc;
    @Autowired private ObjectMapper json;
    @Autowired private UsuarioRepository usuarios;
    @Autowired private ArtistaUsuarioRepository artistas;

    @Test
    void reemplazaCadaFuenteSinBorrarLasDemas() throws Exception {
        String correo = "historial.fuentes@example.com";
        String token = registrarse(correo);
        Long usuarioId = usuarios.findByCorreo(correo).orElseThrow().getId();
        artistas.saveAllAndFlush(java.util.List.of(
                new ArtistaUsuario(usuarioId, "muse", "Muse", 8, OrigenArtista.SPOTIFY, Instant.now()),
                new ArtistaUsuario(usuarioId, "porter", "Porter", 0, OrigenArtista.MANUAL, Instant.now())));

        mvc.perform(multipart(API + "/usuarios/me/historial/youtube")
                        .file(ejemplo("watch-history.json")).header("Authorization", token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.reproduccionesLeidas").value(4))
                .andExpect(jsonPath("$.artistasGuardados").value(3));
        mvc.perform(multipart(API + "/usuarios/me/historial/csv")
                        .file(ejemplo("valido.csv")).header("Authorization", token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.reproduccionesLeidas").value(60))
                .andExpect(jsonPath("$.artistasGuardados").value(3));

        var youtube = archivo("historial de reproducciones.json", """
                [{"header":"YouTube Music","subtitles":[{"name":"J. Cole - Topic"}]}]
                """);
        mvc.perform(multipart(API + "/usuarios/me/historial/youtube")
                        .file(youtube).header("Authorization", token))
                .andExpect(status().isOk());
        assertThat(artistas.findByUsuarioId(usuarioId)).hasSize(6);
        mvc.perform(multipart(API + "/usuarios/me/historial/csv")
                        .file(archivo("nuevo.csv", "artista,reproducciones\nJ. Cole,12\n"))
                        .header("Authorization", token))
                .andExpect(status().isOk());

        assertThat(artistas.findByUsuarioId(usuarioId))
                .extracting(ArtistaUsuario::getOrigen, ArtistaUsuario::getNombreMostrado, ArtistaUsuario::getReproducciones)
                .containsExactlyInAnyOrder(
                        tuple(OrigenArtista.SPOTIFY, "Muse", 8),
                        tuple(OrigenArtista.MANUAL, "Porter", 0),
                        tuple(OrigenArtista.YOUTUBE, "J. Cole", 1),
                        tuple(OrigenArtista.CSV, "J. Cole", 12));
    }

    @Test
    void rechazaArchivosInvalidosOMezcladosSinCambiarLaImportacionAnterior() throws Exception {
        String correo = "historial.invalido@example.com";
        String token = registrarse(correo);
        Long usuarioId = usuarios.findByCorreo(correo).orElseThrow().getId();
        mvc.perform(multipart(API + "/usuarios/me/historial/csv")
                        .file(ejemplo("valido.csv")).header("Authorization", token))
                .andExpect(status().isOk());
        mvc.perform(multipart(API + "/usuarios/me/historial/youtube")
                        .file(ejemplo("watch-history.json")).header("Authorization", token))
                .andExpect(status().isOk());
        var idsPrevios = artistas.findByUsuarioId(usuarioId).stream().map(ArtistaUsuario::getId).toList();

        mvc.perform(multipart(API + "/usuarios/me/historial/csv")
                        .file(ejemplo("valido.csv")).file(ejemplo("sin-encabezado.csv"))
                        .header("Authorization", token))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.mensaje").value(org.hamcrest.Matchers.containsString("artista,reproducciones")));
        mvc.perform(multipart(API + "/usuarios/me/historial/youtube")
                        .file(archivo("historial.json", "[{")).header("Authorization", token))
                .andExpect(status().isBadRequest());
        mvc.perform(multipart(API + "/usuarios/me/historial/spotify")
                        .file(ejemplo("watch-history.json")).header("Authorization", token))
                .andExpect(status().isBadRequest());
        mvc.perform(multipart(API + "/usuarios/me/historial/youtube")
                        .file(ejemplo("valido.csv")).header("Authorization", token))
                .andExpect(status().isBadRequest());

        assertThat(artistas.findByUsuarioId(usuarioId))
                .extracting(ArtistaUsuario::getId).containsExactlyInAnyOrderElementsOf(idsPrevios);
    }

    private String registrarse(String correo) throws Exception {
        String credenciales = json.writeValueAsString(Map.of("correo", correo, "password", "clave12345"));
        mvc.perform(post(API + "/usuarios/registro").contentType("application/json")
                        .content(json.writeValueAsString(Map.of(
                                "nombre", "Prueba", "correo", correo, "password", "clave12345"))))
                .andExpect(status().isCreated());
        String respuesta = mvc.perform(post(API + "/usuarios/login").contentType("application/json")
                        .content(credenciales))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        return "Bearer " + json.readTree(respuesta).get("token").asText();
    }

    private MockMultipartFile ejemplo(String nombre) throws Exception {
        byte[] contenido = new ClassPathResource("historial/" + nombre).getContentAsByteArray();
        return new MockMultipartFile("archivos", nombre, "application/octet-stream", contenido);
    }

    private MockMultipartFile archivo(String nombre, String contenido) {
        return new MockMultipartFile("archivos", nombre, "application/octet-stream",
                contenido.getBytes(StandardCharsets.UTF_8));
    }
}
