package com.memelomanos.finderconciertos.aceptacion;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.memelomanos.finderconciertos.model.Concierto;
import com.memelomanos.finderconciertos.repository.ConciertoRepository;
import java.time.Duration;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.transaction.annotation.Transactional;

/**
 * Metrica del PRD: "El tiempo de respuesta de las busquedas debe ser menor
 * a 500 ms" (#164). Llena la base con 1 000 conciertos y mide la busqueda
 * paginada con distintos filtros, pasando por toda la API.
 *
 * <p>Primero se hacen unas llamadas de calentamiento (la primera consulta
 * siempre es mas lenta) y despues se mide cada busqueda varias veces; la
 * prueba falla si alguna medicion pasa de 500 ms.
 *
 * <p>Solo corre si DB_URL esta definida, como EsquemaBaseDeDatosTest.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@EnabledIfEnvironmentVariable(named = "DB_URL", matches = ".+")
@Transactional
@DisplayName("Métricas de éxito del PRD: rendimiento de la búsqueda")
class RendimientoBusquedaTest {

    private static final Logger log = LoggerFactory.getLogger(RendimientoBusquedaTest.class);

    private static final int CONCIERTOS = 1_000;
    private static final int CALENTAMIENTO = 3;
    private static final int MEDICIONES = 10;
    private static final Duration LIMITE = Duration.ofMillis(500);

    private static final String[] ARTISTAS = {
        "Zoé", "Caifanes", "Natalia Lafourcade", "Café Tacvba", "Molotov", "Enjambre",
        "Porter", "Kinky", "Julieta Venegas", "Maná", "Siddhartha", "Little Jesus",
        "Carla Morrison", "Hello Seahorse!", "Division Minúscula", "Panteón Rococó",
        "El Gran Silencio", "Jumbo", "Allison", "Belanova",
    };

    private static final String[] CIUDADES = {
        "Ciudad de México", "Guadalajara", "Monterrey", "Puebla", "Querétaro",
        "Tijuana", "Mérida", "León",
    };

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ConciertoRepository conciertoRepository;

    @BeforeEach
    void llenarCatalogo() {
        LocalDate inicio = LocalDate.of(2030, 1, 1);
        List<Concierto> conciertos = new ArrayList<>(CONCIERTOS);
        for (int i = 0; i < CONCIERTOS; i++) {
            conciertos.add(new Concierto(
                    ARTISTAS[i % ARTISTAS.length],
                    inicio.plusDays(i % 365),
                    CIUDADES[i % CIUDADES.length],
                    "Foro " + (i % 25)));
        }
        conciertoRepository.saveAllAndFlush(conciertos);
    }

    @Test
    @DisplayName("Búsqueda sin filtros, primera página, en menos de 500 ms")
    void sinFiltros() throws Exception {
        medir("sin filtros", get("/api/v1/conciertos"));
    }

    @Test
    @DisplayName("Búsqueda por artista en menos de 500 ms")
    void porArtista() throws Exception {
        medir("artista", get("/api/v1/conciertos").param("artista", "zo"));
    }

    @Test
    @DisplayName("Búsqueda por ciudad en menos de 500 ms")
    void porCiudad() throws Exception {
        medir("ciudad", get("/api/v1/conciertos").param("ciudad", "Guadalajara"));
    }

    @Test
    @DisplayName("Búsqueda por rango de fechas en menos de 500 ms")
    void porFechas() throws Exception {
        medir("fechas", get("/api/v1/conciertos")
                .param("fechaDesde", "2030-03-01")
                .param("fechaHasta", "2030-06-30"));
    }

    @Test
    @DisplayName("Búsqueda con todos los filtros en menos de 500 ms")
    void filtrosCombinados() throws Exception {
        medir("combinada", get("/api/v1/conciertos")
                .param("artista", "Caifanes")
                .param("ciudad", "Monterrey")
                .param("fechaDesde", "2030-01-01")
                .param("fechaHasta", "2030-12-31"));
    }

    @Test
    @DisplayName("Una página lejana (página 40 de 50) en menos de 500 ms")
    void paginaLejana() throws Exception {
        medir("pagina lejana", get("/api/v1/conciertos").param("pagina", "40").param("tamano", "20"));
    }

    private void medir(String nombre, MockHttpServletRequestBuilder peticion) throws Exception {
        for (int i = 0; i < CALENTAMIENTO; i++) {
            mockMvc.perform(peticion).andExpect(status().isOk());
        }

        long maximo = 0;
        long total = 0;
        for (int i = 0; i < MEDICIONES; i++) {
            long inicio = System.nanoTime();
            mockMvc.perform(peticion).andExpect(status().isOk());
            long duracion = System.nanoTime() - inicio;
            maximo = Math.max(maximo, duracion);
            total += duracion;
        }

        long maximoMs = Duration.ofNanos(maximo).toMillis();
        long promedioMs = Duration.ofNanos(total / MEDICIONES).toMillis();
        log.info("Rendimiento busqueda [{}] con {} conciertos: promedio {} ms, maximo {} ms",
                nombre, CONCIERTOS, promedioMs, maximoMs);

        assertThat(Duration.ofNanos(maximo))
                .as("La busqueda '%s' tardo %d ms (limite: %d ms)", nombre, maximoMs, LIMITE.toMillis())
                .isLessThan(LIMITE);
    }
}
