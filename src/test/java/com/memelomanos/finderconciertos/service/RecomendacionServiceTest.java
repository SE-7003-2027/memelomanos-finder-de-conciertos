package com.memelomanos.finderconciertos.service;

import com.memelomanos.finderconciertos.RelojDePrueba;
import com.memelomanos.finderconciertos.model.ArtistaRecomendacion;
import com.memelomanos.finderconciertos.model.Concierto;
import com.memelomanos.finderconciertos.model.ConciertoRecomendado;
import com.memelomanos.finderconciertos.model.PaginaRecomendacionesResponse;
import com.memelomanos.finderconciertos.repository.ConciertoRepository;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Set;
import java.time.Duration;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.test.util.ReflectionTestUtils;
import static org.junit.jupiter.api.Assertions.*;

@DisplayName("Servicio de recomendaciones")
class RecomendacionServiceTest {

    private final LocalDate hoy = LocalDate.of(2026, 11, 25);
    private RecomendacionService servicio;
    private ConciertoRepository conciertoRepository;
    private ArtistaService artistaService;

    @BeforeEach
    void configurarServicio() {
        var reloj = new RelojDePrueba(
                Instant.parse("2026-11-25T12:00:00Z"));

        conciertoRepository = Mockito.mock(ConciertoRepository.class);
        artistaService = Mockito.mock(ArtistaService.class);

        Mockito.when(artistaService.obtenerSimilares(
                Mockito.anyString(),
                Mockito.anyInt()))
                .thenReturn(List.of());

        servicio = new RecomendacionService(
                conciertoRepository,
                artistaService,
                reloj);
    }

    private void configurarConciertos(List<Concierto> conciertos) {
        Mockito.when(conciertoRepository.findAll(
                Mockito.<Specification<Concierto>>any(),
                Mockito.any(Sort.class)))
                .thenReturn(conciertos);
    }

    @Test
    void recomendar_excluyeConciertosFavoritos() {
        Concierto favorito = concierto(1L, "Queen", hoy.plusDays(10));
        Concierto recomendado = concierto(2L, "Queen", hoy.plusDays(15));

        configurarConciertos(List.of(favorito, recomendado));

        List<ConciertoRecomendado> resultado = servicio.recomendar(
                List.of(directo("Queen", 1.0)),
                null, null, null,
                Set.of(1L));

        assertEquals(1, resultado.size());
        assertEquals(2L, resultado.get(0).concierto().getId());
    }

    @Test
    void recomendar_ignoraConciertosPasados() {
        Concierto pasado = concierto(1L, "Queen", hoy.minusDays(1));
        Concierto futuro = concierto(2L, "Queen", hoy.plusDays(1));

        configurarConciertos(List.of(pasado, futuro));

        List<ConciertoRecomendado> resultado = servicio.recomendar(
                List.of(directo("Queen", 1.0)),
                null, null, null,
                Set.of());

        assertEquals(1, resultado.size());
        assertEquals(2L, resultado.get(0).concierto().getId());
    }

    @Test
    void recomendar_ignoraConciertosNoDisponibles() {
        Concierto concierto = concierto(1L, "Queen", hoy.plusDays(5));
        concierto.setDisponible(false);

        configurarConciertos(List.of(concierto));

        List<ConciertoRecomendado> resultado = servicio.recomendar(
                List.of(directo("Queen", 1.0)),
                null, null, null,
                Set.of());

        assertTrue(resultado.isEmpty());
    }

         @Test
         void recomendar_priorizaArtistaDirectoSobreSimilar() {
        Concierto concierto = concierto(1L, "Queen", hoy.plusDays(10));

        configurarConciertos(List.of(concierto));

        List<ArtistaRecomendacion> artistas = List.of(
                directo("Queen", 0.8),
                new ArtistaRecomendacion(
                        "Queen", 0.4, "Coldplay", true));

        List<ConciertoRecomendado> resultado = servicio.recomendar(
                artistas, null, null, null, Set.of());

        assertEquals(1, resultado.size());
        assertFalse(resultado.get(0).artistaSimilar());
        assertEquals("Escuchas a Queen", resultado.get(0).motivo());
    }

    @Test
    void recomendar_ordenaPorPuntuacionYFecha() {
        Concierto cercano = concierto(1L, "Queen", hoy.plusDays(10));
        Concierto lejano = concierto(2L, "Coldplay", hoy.plusDays(100));

        configurarConciertos(List.of(lejano, cercano));

        List<ConciertoRecomendado> resultado = servicio.recomendar(
                List.of(
                        directo("Queen", 0.8),
                        directo("Coldplay", 0.8)),
                null, null, null,
                Set.of());

        assertEquals(1L, resultado.get(0).concierto().getId());
        assertTrue(resultado.get(0).puntuacion()
                > resultado.get(1).puntuacion());
    }

    @Test
    void calcularFactorFecha_respetaLimitesDeAdr009() {
        assertEquals(
                1.0,
                servicio.calcularFactorFecha(hoy, hoy.plusDays(30)),
                0.0001);

        assertEquals(
                0.5,
                servicio.calcularFactorFecha(hoy, hoy.plusDays(365)),
                0.0001);
    }

    @Test
    void recomendar_calculaPesoDeArtistaSimilar() {
        Concierto concierto = concierto(1L, "Muse", hoy.plusDays(10));

        configurarConciertos(List.of(concierto));

        List<ConciertoRecomendado> resultado = servicio.recomendar(
                List.of(new ArtistaRecomendacion(
                        "Muse", 0.6, "Radiohead", true)),
                null, null, null,
                Set.of());

        assertEquals(1, resultado.size());
        assertEquals(0.6, resultado.get(0).puntuacion(), 0.0001);
        assertEquals(
                "Parecido a Radiohead, que escuchas",
                resultado.get(0).motivo());
    }

    @Test
    void paginar_retornaMetadatosCorrectos() {
        List<ConciertoRecomendado> recomendaciones = List.of(
                recomendado(1L, "Queen"),
                recomendado(2L, "Muse"),
                recomendado(3L, "Coldplay"));

        PaginaRecomendacionesResponse resultado =
                servicio.paginar(recomendaciones, 1, 2, false);

        assertEquals(1, resultado.pagina());
        assertEquals(2, resultado.tamano());
        assertEquals(3, resultado.totalElementos());
        assertEquals(2, resultado.totalPaginas());
        assertEquals(1, resultado.contenido().size());
        assertFalse(resultado.sinHistorial());
    }

    @Test
    void paginar_rechazaPaginaNegativa() {
        assertThrows(
                IllegalArgumentException.class,
                () -> servicio.paginar(List.of(), -1, 20, false));
    }

    @Test
    void paginar_rechazaTamanoInvalido() {
        assertThrows(
                IllegalArgumentException.class,
                () -> servicio.paginar(List.of(), 0, 101, false));
    }

    @Test
    void recomendarParaUsuario_siNoTieneHistorial_retornaPaginaVacia() {
        PaginaRecomendacionesResponse resultado =
                servicio.recomendarParaUsuario(
                        List.of(),
                        null,
                        null,
                        null,
                        Set.of(),
                        0,
                        20);

        assertTrue(resultado.sinHistorial());
        assertTrue(resultado.contenido().isEmpty());
        assertEquals(0, resultado.totalElementos());

        Mockito.verifyNoInteractions(conciertoRepository);
        Mockito.verifyNoInteractions(artistaService);
    }

    @Test
    void recomendarParaUsuario_siLastFmFalla_conservaArtistasDirectos() {
        Concierto concierto =
                concierto(1L, "Queen", hoy.plusDays(10));

        configurarConciertos(List.of(concierto));

        Mockito.when(artistaService.obtenerSimilares(
                "Queen",
                ArtistaService.MAXIMO_SIMILARES))
                .thenThrow(new RuntimeException("Last.fm no disponible"));

        PaginaRecomendacionesResponse resultado =
                servicio.recomendarParaUsuario(
                        List.of(directo("Queen", 1.0)),
                        null,
                        null,
                        null,
                        Set.of(),
                        0,
                        20);

        assertFalse(resultado.sinHistorial());
        assertEquals(1, resultado.contenido().size());
        assertEquals(
                "Escuchas a Queen",
                resultado.contenido().get(0).motivo());
    }

    @Test
    void recomendarParaUsuario_procesaDatosDePruebaEnMenosDe500Ms() {
        Concierto concierto =
                concierto(1L, "Queen", hoy.plusDays(10));

        configurarConciertos(List.of(concierto));

        assertTimeout(Duration.ofMillis(500), () -> {
            PaginaRecomendacionesResponse resultado =
                    servicio.recomendarParaUsuario(
                            List.of(directo("Queen", 1.0)),
                            null,
                            null,
                            null,
                            Set.of(),
                            0,
                            20);

            assertEquals(1, resultado.contenido().size());
        });
    }

    private ArtistaRecomendacion directo(String nombre, double peso) {
        return new ArtistaRecomendacion(nombre, peso, null, false);
    }

    private Concierto concierto(Long id, String artista, LocalDate fecha) {
        Concierto concierto = new Concierto();
        ReflectionTestUtils.setField(concierto, "id", id);
        concierto.setArtista(artista);
        concierto.setFecha(fecha);
        concierto.setDisponible(true);
        return concierto;
    }

    private ConciertoRecomendado recomendado(Long id, String artista) {
        return new ConciertoRecomendado(
                concierto(id, artista, hoy.plusDays(10)),
                0.8,
                "Escuchas a " + artista,
                false);
    }
}
