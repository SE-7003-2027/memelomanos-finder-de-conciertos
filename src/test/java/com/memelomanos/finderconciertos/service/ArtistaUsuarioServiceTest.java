package com.memelomanos.finderconciertos.service;

import com.memelomanos.finderconciertos.RelojDePrueba;
import com.memelomanos.finderconciertos.model.ArtistaUsuario;
import com.memelomanos.finderconciertos.model.ArtistaUsuarioResponse;
import com.memelomanos.finderconciertos.model.OrigenArtista;
import com.memelomanos.finderconciertos.repository.ArtistaUsuarioRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@DisplayName("Servicio de Artistas de Usuario (ADR-009)")
class ArtistaUsuarioServiceTest {

    private static final Instant INSTANTE = Instant.parse("2026-12-28T12:00:00Z");

    private ArtistaUsuarioRepository repository;
    private ArtistaUsuarioService servicio;

    @BeforeEach
    void setUp() {
        repository = mock(ArtistaUsuarioRepository.class);
        servicio = new ArtistaUsuarioService(repository, new RelojDePrueba(INSTANTE));
    }

    @Test
    @DisplayName("Normaliza el nombre igual que el agregador y actualiza si ya existía como manual")
    void agregarManual_NormalizaYEvitaDuplicados() {
        ArtistaUsuario existente = new ArtistaUsuario(
                7L, "zoe", "ZOE", 0, OrigenArtista.MANUAL, INSTANTE.minusSeconds(60));
        when(repository.findByUsuarioIdAndArtistaAndOrigen(7L, "zoe", OrigenArtista.MANUAL))
                .thenReturn(Optional.of(existente));
        when(repository.save(existente)).thenReturn(existente);
        when(repository.findByUsuarioId(7L)).thenReturn(List.of(existente));

        ArtistaUsuarioResponse respuesta = servicio.agregarManual(7L, "  Zoé  ");

        assertThat(existente.getNombreMostrado()).isEqualTo("Zoé");
        assertThat(existente.getActualizadoEn()).isEqualTo(INSTANTE);
        assertThat(respuesta).isEqualTo(
                new ArtistaUsuarioResponse("Zoé", List.of(OrigenArtista.MANUAL), 0, 1.0));
        verify(repository).save(existente);
    }

    @Test
    @DisplayName("Ordena manuales primero y calcula pesos proporcionales por fuente sin mezclar usuarios")
    void obtenerArtistasTop_CalculaPesosYCombinaFuentes() {
        List<ArtistaUsuario> registros = List.of(
                new ArtistaUsuario(7L, "zoe", "Zoé", 0, OrigenArtista.MANUAL, INSTANTE),
                new ArtistaUsuario(7L, "zoe", "ZOE", 50, OrigenArtista.SPOTIFY, INSTANTE),
                new ArtistaUsuario(7L, "caifanes", "Caifanes", 100, OrigenArtista.SPOTIFY, INSTANTE),
                new ArtistaUsuario(7L, "porter", "Porter", 25, OrigenArtista.SPOTIFY, INSTANTE),
                new ArtistaUsuario(7L, "cafe tacvba", "Café Tacvba", 20, OrigenArtista.YOUTUBE, INSTANTE),
                new ArtistaUsuario(7L, "porter", "Porter", 16, OrigenArtista.YOUTUBE, INSTANTE));
        when(repository.findByUsuarioId(7L)).thenReturn(registros);

        List<ArtistaUsuarioResponse> top = servicio.obtenerArtistasTop(7L, 3);

        assertThat(top).containsExactly(
                new ArtistaUsuarioResponse(
                        "Zoé", List.of(OrigenArtista.MANUAL, OrigenArtista.SPOTIFY), 50, 1.0),
                new ArtistaUsuarioResponse("Caifanes", List.of(OrigenArtista.SPOTIFY), 100, 1.0),
                new ArtistaUsuarioResponse("Café Tacvba", List.of(OrigenArtista.YOUTUBE), 20, 1.0));

        List<ArtistaUsuarioResponse> todos = servicio.listarArtistas(7L);
        assertThat(todos).hasSize(4);
        assertThat(todos.getLast()).isEqualTo(
                new ArtistaUsuarioResponse(
                        "Porter", List.of(OrigenArtista.SPOTIFY, OrigenArtista.YOUTUBE), 41, 0.8));
    }

    @Test
    @DisplayName("Regresa lista vacía si el usuario no tiene artistas")
    void listarArtistas_SinRegistros_RegresaListaVacia() {
        when(repository.findByUsuarioId(7L)).thenReturn(List.of());

        assertThat(servicio.obtenerArtistasTop(7L, ArtistaUsuarioService.LIMITE_DEFECTO)).isEmpty();
    }

    @Test
    @DisplayName("Elimina por usuarioId y nombre normalizado, incluyendo diagonales como AC/DC")
    void eliminarArtista_NormalizaNombre() {
        servicio.eliminarArtista(7L, "  AC/DC ");

        verify(repository).deleteByUsuarioIdAndArtista(7L, "ac/dc");
    }

    @Test
    @DisplayName("Valida nombre vacío y límites fuera de rango")
    void validaciones_LanzaIllegalArgumentException() {
        assertThatThrownBy(() -> servicio.agregarManual(7L, "   "))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> servicio.eliminarArtista(7L, null))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> servicio.obtenerArtistasTop(7L, 0))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> servicio.obtenerArtistasTop(7L, 51))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    @DisplayName("Crea nuevo registro manual cuando el artista no existía")
    void agregarManual_NuevoRegistro() {
        when(repository.findByUsuarioIdAndArtistaAndOrigen(7L, "ac/dc", OrigenArtista.MANUAL))
                .thenReturn(Optional.empty());
        when(repository.save(any(ArtistaUsuario.class))).thenAnswer(inv -> inv.getArgument(0));
        when(repository.findByUsuarioId(7L)).thenReturn(List.of());

        ArtistaUsuarioResponse respuesta = servicio.agregarManual(7L, "AC/DC");

        assertThat(respuesta).isEqualTo(
                new ArtistaUsuarioResponse("AC/DC", List.of(OrigenArtista.MANUAL), 0, 1.0));
    }
}
