package com.memelomanos.finderconciertos.aceptacion;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.empty;
import static org.hamcrest.Matchers.everyItem;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.is;
import static org.hamcrest.Matchers.notNullValue;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.memelomanos.finderconciertos.integracion.soundcloud.SoundCloudCliente;
import com.memelomanos.finderconciertos.integracion.soundcloud.SoundCloudOEmbedCliente;
import com.memelomanos.finderconciertos.model.Concierto;
import com.memelomanos.finderconciertos.repository.ConciertoRepository;
import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.client.ResourceAccessException;

/**
 * Pruebas de aceptacion de las metricas de exito del PRD (#164). Cada prueba
 * recorre la API completa (seguridad, controllers, servicios y PostgreSQL),
 * como lo haria la interfaz. La tabla de metricas esta en docs/metricas.md.
 *
 * <p>Solo SoundCloud se simula, para poder comprobar que una falla suya no
 * rompe el detalle del concierto.
 *
 * <p>Como {@link com.memelomanos.finderconciertos.EsquemaBaseDeDatosTest},
 * necesita una base real y solo corre si DB_URL esta definida (el CI la
 * define). Cada prueba corre en una transaccion que se deshace al terminar.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@EnabledIfEnvironmentVariable(named = "DB_URL", matches = ".+")
@Transactional
@DisplayName("Métricas de éxito del PRD")
class MetricasPrdTest {

    private static final String API = "/api/v1";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private ConciertoRepository conciertoRepository;

    @MockBean
    private SoundCloudOEmbedCliente oEmbedCliente;

    @MockBean
    private SoundCloudCliente soundCloudCliente;

    private Concierto zoeCdmx;
    private Concierto zoeGdl;
    private Concierto caifanesMty;
    private Concierto natalia;

    @BeforeEach
    void guardarCatalogo() {
        zoeCdmx = guardar("Zoé", LocalDate.of(2030, 3, 10), "Ciudad de México", "Palacio de los Deportes");
        zoeGdl = guardar("Zoé", LocalDate.of(2030, 5, 2), "Guadalajara", "Auditorio Telmex");
        caifanesMty = guardar("Caifanes", LocalDate.of(2030, 4, 20), "Monterrey", "Arena Monterrey");
        natalia = guardar("Natalia Lafourcade", LocalDate.of(2030, 8, 15), "Ciudad de México", "Auditorio Nacional");
    }

    // --- Métrica: los filtros devuelven resultados que cumplen los criterios ---

    @Test
    @DisplayName("Filtro por artista: sin distinguir mayúsculas y por coincidencia parcial")
    void filtroPorArtista() throws Exception {
        mockMvc.perform(get(API + "/conciertos").param("artista", "zo"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElementos", is(2)))
                .andExpect(jsonPath("$.contenido[*].artista", everyItem(is("Zoé"))));
    }

    @Test
    @DisplayName("Filtro por ciudad")
    void filtroPorCiudad() throws Exception {
        mockMvc.perform(get(API + "/conciertos").param("ciudad", "ciudad de méxico"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElementos", is(2)))
                .andExpect(jsonPath("$.contenido[*].ciudad", everyItem(is("Ciudad de México"))));
    }

    @Test
    @DisplayName("Filtro por rango de fechas, con los extremos incluidos y en orden de fecha")
    void filtroPorFechas() throws Exception {
        mockMvc.perform(get(API + "/conciertos")
                        .param("fechaDesde", "2030-04-20")
                        .param("fechaHasta", "2030-05-02"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElementos", is(2)))
                .andExpect(jsonPath("$.contenido[0].id", is(caifanesMty.getId().intValue())))
                .andExpect(jsonPath("$.contenido[1].id", is(zoeGdl.getId().intValue())));
    }

    @Test
    @DisplayName("Filtros combinados: artista, ciudad y fechas al mismo tiempo")
    void filtrosCombinados() throws Exception {
        mockMvc.perform(get(API + "/conciertos")
                        .param("artista", "Zoé")
                        .param("ciudad", "Guadalajara")
                        .param("fechaDesde", "2030-01-01")
                        .param("fechaHasta", "2030-12-31"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElementos", is(1)))
                .andExpect(jsonPath("$.contenido[0].id", is(zoeGdl.getId().intValue())));
    }

    @Test
    @DisplayName("Un filtro sin coincidencias regresa una página vacía, no un error")
    void filtroSinResultados() throws Exception {
        mockMvc.perform(get(API + "/conciertos").param("artista", "Artista que no existe"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElementos", is(0)))
                .andExpect(jsonPath("$.contenido", empty()));
    }

    @Test
    @DisplayName("Un rango de fechas al revés responde 400 con un mensaje claro")
    void filtroFechasInvertidas() throws Exception {
        mockMvc.perform(get(API + "/conciertos")
                        .param("fechaDesde", "2030-12-31")
                        .param("fechaHasta", "2030-01-01"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.mensaje", containsString("fechaDesde")));
    }

    // --- Métrica: los conciertos guardados se consultan sin errores ---

    @Test
    @DisplayName("El detalle de un concierto guardado se consulta por su id")
    void detalleDeConcierto() throws Exception {
        mockMvc.perform(get(API + "/conciertos/" + natalia.getId()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.artista", is("Natalia Lafourcade")))
                .andExpect(jsonPath("$.lugar", is("Auditorio Nacional")))
                .andExpect(jsonPath("$.fecha", is("2030-08-15")));
    }

    @Test
    @DisplayName("Un concierto que no existe responde 404, no 500")
    void conciertoInexistente() throws Exception {
        mockMvc.perform(get(API + "/conciertos/999999999"))
                .andExpect(status().isNotFound());
    }

    // --- Métrica: inicio de sesión y rutas protegidas ---

    @Test
    @DisplayName("Registro e inicio de sesión regresan un token")
    void registroYLogin() throws Exception {
        String token = registrarYEntrar("metricas.login@ejemplo.com");
        assertThat(token).isNotBlank();
    }

    @Test
    @DisplayName("Una contraseña incorrecta responde 401")
    void loginConPasswordIncorrecta() throws Exception {
        registrarYEntrar("metricas.mala@ejemplo.com");
        mockMvc.perform(post(API + "/usuarios/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json("correo", "metricas.mala@ejemplo.com", "password", "otraClave123")))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("Una ruta protegida rechaza peticiones sin token (401)")
    void rutaProtegidaSinToken() throws Exception {
        mockMvc.perform(get(API + "/usuarios/perfil").param("correo", "nadie@ejemplo.com"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("Una ruta protegida rechaza un token inválido (401)")
    void rutaProtegidaConTokenInvalido() throws Exception {
        mockMvc.perform(get(API + "/usuarios/perfil")
                        .param("correo", "nadie@ejemplo.com")
                        .header("Authorization", "Bearer token.que.no.sirve"))
                .andExpect(status().isUnauthorized());
    }

    // --- Métrica: agregar, consultar y quitar favoritos ---

    @Test
    @DisplayName("Un usuario agrega, consulta y quita un concierto de sus favoritos")
    void flujoDeFavoritos() throws Exception {
        String correo = "metricas.favoritos@ejemplo.com";
        String token = registrarYEntrar(correo);
        long usuarioId = idDeUsuario(correo, token);

        mockMvc.perform(post(API + "/usuarios/favoritos")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"usuarioId\": " + usuarioId + ", \"conciertoId\": " + zoeCdmx.getId() + "}"))
                .andExpect(status().is2xxSuccessful());

        mockMvc.perform(get(API + "/usuarios/" + usuarioId + "/favoritos")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].id", is(zoeCdmx.getId().intValue())));

        mockMvc.perform(delete(API + "/usuarios/" + usuarioId + "/favoritos/" + zoeCdmx.getId())
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isNoContent());

        mockMvc.perform(get(API + "/usuarios/" + usuarioId + "/favoritos")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", empty()));
    }

    // --- Métrica: si SoundCloud falla, el detalle se sigue mostrando ---

    @Test
    @DisplayName("Si SoundCloud no responde, el detalle sigue en 200 y SoundCloud responde 404, no 500")
    void soundCloudCaido() throws Exception {
        when(soundCloudCliente.estaConfigurado()).thenReturn(false);
        when(oEmbedCliente.buscarPerfil(anyString(), anyString()))
                .thenThrow(new ResourceAccessException("SoundCloud no respondio"));
        when(oEmbedCliente.obtenerReproductor(anyString(), anyString()))
                .thenThrow(new ResourceAccessException("SoundCloud no respondio"));

        mockMvc.perform(get(API + "/conciertos/" + caifanesMty.getId()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.artista", is("Caifanes")));

        mockMvc.perform(get(API + "/artistas/Caifanes/soundcloud"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.mensaje", notNullValue()));
    }

    // --- Ayudantes ---

    private Concierto guardar(String artista, LocalDate fecha, String ciudad, String lugar) {
        return conciertoRepository.saveAndFlush(new Concierto(artista, fecha, ciudad, lugar));
    }

    private String registrarYEntrar(String correo) throws Exception {
        mockMvc.perform(post(API + "/usuarios/registro")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json("nombre", "Prueba Métricas", "correo", correo, "password", "clave12345")))
                .andExpect(status().isCreated());

        String respuesta = mockMvc.perform(post(API + "/usuarios/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json("correo", correo, "password", "clave12345")))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        return objectMapper.readTree(respuesta).get("token").asText();
    }

    private long idDeUsuario(String correo, String token) throws Exception {
        String respuesta = mockMvc.perform(get(API + "/usuarios/perfil")
                        .param("correo", correo)
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        JsonNode usuario = objectMapper.readTree(respuesta);
        return usuario.get("id").asLong();
    }

    private String json(String... clavesYValores) throws Exception {
        Map<String, String> datos = new LinkedHashMap<>();
        for (int i = 0; i < clavesYValores.length; i += 2) {
            datos.put(clavesYValores[i], clavesYValores[i + 1]);
        }
        return objectMapper.writeValueAsString(datos);
    }
}
