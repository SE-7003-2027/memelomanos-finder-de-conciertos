package com.memelomanos.finderconciertos.aceptacion;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.empty;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.is;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.memelomanos.finderconciertos.integracion.lastfm.ArtistaSimilar;
import com.memelomanos.finderconciertos.integracion.lastfm.LastFmCliente;
import com.memelomanos.finderconciertos.model.Concierto;
import com.memelomanos.finderconciertos.repository.ConciertoRepository;
import java.time.Duration;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.transaction.annotation.Transactional;

/**
 * Metricas de las recomendaciones (ADR-009, segunda parte de #164). Recorren
 * la API completa con PostgreSQL: el usuario agrega sus artistas, pide sus
 * recomendaciones y se revisa que solo lleguen conciertos validos.
 *
 * <p>Solo Last.fm se simula, para no depender de la red ni de una clave Pro.
 * Cada prueba usa artistas con nombres propios, porque ArtistaService guarda
 * los similares en cache 24 horas.
 *
 * <p>Solo corre si DB_URL esta definida, como EsquemaBaseDeDatosTest.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@EnabledIfEnvironmentVariable(named = "DB_URL", matches = ".+")
@Transactional
@DisplayName("Métricas de éxito del PRD: recomendaciones")
class MetricasRecomendacionesTest {

    private static final Logger log = LoggerFactory.getLogger(MetricasRecomendacionesTest.class);

    private static final String API = "/api/v1";
    private static final String RECOMENDADOS = API + "/usuarios/me/conciertos-recomendados";
    private static final LocalDate DENTRO_DE_UN_MES = LocalDate.now().plusMonths(1);
    private static final Duration LIMITE = Duration.ofMillis(500);

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private ConciertoRepository conciertoRepository;

    @MockBean
    private LastFmCliente lastFm;

    // --- Métrica: el usuario sin historial recibe una invitación, no un error ---

    @Test
    @DisplayName("Sin artistas, las recomendaciones responden 200 con sinHistorial = true")
    void sinHistorial() throws Exception {
        String token = registrarYEntrar("recomendaciones.vacio@ejemplo.com");

        mockMvc.perform(get(RECOMENDADOS).header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.sinHistorial", is(true)))
                .andExpect(jsonPath("$.contenido", empty()));
    }

    // --- Métrica: con historial se ven los artistas y sus conciertos ---

    @Test
    @DisplayName("Con un artista, se ve en sus artistas top y se recomiendan sus conciertos con el motivo")
    void recomiendaConciertosDelArtista() throws Exception {
        when(lastFm.buscarSimilares(anyString(), anyInt())).thenReturn(List.of());
        String token = registrarYEntrar("recomendaciones.directo@ejemplo.com");
        agregarArtista(token, "Métricas Directo");
        Concierto concierto = guardar("Métricas Directo", DENTRO_DE_UN_MES, true);
        guardar("Otro Artista Cualquiera", DENTRO_DE_UN_MES, true);

        mockMvc.perform(get(API + "/usuarios/me/artistas-top").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].nombre", is("Métricas Directo")));

        mockMvc.perform(get(RECOMENDADOS).header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.sinHistorial", is(false)))
                .andExpect(jsonPath("$.totalElementos", is(1)))
                .andExpect(jsonPath("$.contenido[0].concierto.id", is(concierto.getId().intValue())))
                .andExpect(jsonPath("$.contenido[0].artistaSimilar", is(false)))
                .andExpect(jsonPath("$.contenido[0].motivo", containsString("Métricas Directo")));
    }

    // --- Métrica: nunca recomienda pasados, no disponibles ni favoritos ---

    @Test
    @DisplayName("No recomienda conciertos pasados, no disponibles ni que ya están en favoritos")
    void excluyeConciertosInvalidos() throws Exception {
        when(lastFm.buscarSimilares(anyString(), anyInt())).thenReturn(List.of());
        String token = registrarYEntrar("recomendaciones.filtros@ejemplo.com");
        agregarArtista(token, "Métricas Filtros");

        Concierto valido = guardar("Métricas Filtros", DENTRO_DE_UN_MES, true);
        guardar("Métricas Filtros", LocalDate.now().minusDays(10), true);
        guardar("Métricas Filtros", DENTRO_DE_UN_MES.plusDays(1), false);
        Concierto favorito = guardar("Métricas Filtros", DENTRO_DE_UN_MES.plusDays(2), true);

        mockMvc.perform(post(API + "/usuarios/me/favoritos")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"conciertoId\": " + favorito.getId() + "}"))
                .andExpect(status().is2xxSuccessful());

        mockMvc.perform(get(RECOMENDADOS).header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElementos", is(1)))
                .andExpect(jsonPath("$.contenido[0].concierto.id", is(valido.getId().intValue())));
    }

    // --- Métrica: recomienda artistas similares cuando Last.fm responde ---

    @Test
    @DisplayName("Recomienda conciertos de artistas similares y lo indica en el motivo")
    void recomiendaArtistasSimilares() throws Exception {
        when(lastFm.buscarSimilares(anyString(), anyInt()))
                .thenReturn(List.of(new ArtistaSimilar("Métricas Parecido", 0.9)));
        String token = registrarYEntrar("recomendaciones.similar@ejemplo.com");
        agregarArtista(token, "Métricas Origen");
        Concierto similar = guardar("Métricas Parecido", DENTRO_DE_UN_MES, true);

        mockMvc.perform(get(RECOMENDADOS).header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.contenido[*].concierto.id", hasItem(similar.getId().intValue())))
                .andExpect(jsonPath("$.contenido[?(@.concierto.id == " + similar.getId() + ")].artistaSimilar",
                        hasItem(true)));
    }

    // --- Métrica: si Last.fm falla, se recomiendan los artistas del usuario ---

    @Test
    @DisplayName("Si Last.fm no responde, se siguen recomendando los conciertos de los artistas del usuario")
    void lastFmCaido() throws Exception {
        when(lastFm.buscarSimilares(anyString(), anyInt()))
                .thenThrow(new RuntimeException("Last.fm no respondió"));
        String token = registrarYEntrar("recomendaciones.lastfm@ejemplo.com");
        agregarArtista(token, "Métricas Sin Lastfm");
        Concierto concierto = guardar("Métricas Sin Lastfm", DENTRO_DE_UN_MES, true);

        mockMvc.perform(get(RECOMENDADOS).header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.contenido[0].concierto.id", is(concierto.getId().intValue())));
    }

    // --- Métrica: las recomendaciones responden en menos de 500 ms ---

    @Test
    @DisplayName("Con 1 000 conciertos y 20 artistas, las recomendaciones responden en menos de 500 ms")
    void rendimiento() throws Exception {
        when(lastFm.buscarSimilares(anyString(), anyInt())).thenReturn(List.of());
        String token = registrarYEntrar("recomendaciones.rendimiento@ejemplo.com");

        List<Concierto> conciertos = new ArrayList<>();
        for (int i = 0; i < 1_000; i++) {
            conciertos.add(new Concierto("Métricas Artista " + (i % 40),
                    DENTRO_DE_UN_MES.plusDays(i % 300), "Ciudad " + (i % 8), "Foro " + (i % 25)));
        }
        conciertoRepository.saveAllAndFlush(conciertos);
        for (int i = 0; i < 20; i++) {
            agregarArtista(token, "Métricas Artista " + i);
        }

        MockHttpServletRequestBuilder peticion = get(RECOMENDADOS)
                .param("tamano", "20")
                .header("Authorization", "Bearer " + token);
        for (int i = 0; i < 3; i++) {
            mockMvc.perform(peticion).andExpect(status().isOk());
        }

        long maximo = 0;
        long total = 0;
        for (int i = 0; i < 10; i++) {
            long inicio = System.nanoTime();
            mockMvc.perform(peticion).andExpect(status().isOk());
            long duracion = System.nanoTime() - inicio;
            maximo = Math.max(maximo, duracion);
            total += duracion;
        }

        long maximoMs = Duration.ofNanos(maximo).toMillis();
        log.info("Rendimiento recomendaciones con 1000 conciertos y 20 artistas: promedio {} ms, maximo {} ms",
                Duration.ofNanos(total / 10).toMillis(), maximoMs);
        assertThat(Duration.ofNanos(maximo))
                .as("Las recomendaciones tardaron %d ms (limite: %d ms)", maximoMs, LIMITE.toMillis())
                .isLessThan(LIMITE);
    }

    // --- Ayudantes ---

    private Concierto guardar(String artista, LocalDate fecha, boolean disponible) {
        Concierto concierto = new Concierto(artista, fecha, "Ciudad de México", "Foro de Pruebas");
        concierto.setDisponible(disponible);
        return conciertoRepository.saveAndFlush(concierto);
    }

    private void agregarArtista(String token, String nombre) throws Exception {
        mockMvc.perform(post(API + "/usuarios/me/artistas")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json("nombre", nombre)))
                .andExpect(status().isCreated());
    }

    private String registrarYEntrar(String correo) throws Exception {
        mockMvc.perform(post(API + "/usuarios/registro")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json("nombre", "Prueba Recomendaciones", "correo", correo, "password", "clave12345")))
                .andExpect(status().isCreated());

        String respuesta = mockMvc.perform(post(API + "/usuarios/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json("correo", correo, "password", "clave12345")))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        JsonNode cuerpo = objectMapper.readTree(respuesta);
        return cuerpo.get("token").asText();
    }

    private String json(String... clavesYValores) throws Exception {
        Map<String, String> datos = new LinkedHashMap<>();
        for (int i = 0; i < clavesYValores.length; i += 2) {
            datos.put(clavesYValores[i], clavesYValores[i + 1]);
        }
        return objectMapper.writeValueAsString(datos);
    }
}
