package com.memelomanos.finderconciertos.service;

import org.junit.jupiter.api.DisplayName;

import com.memelomanos.finderconciertos.RelojDePrueba;
import com.memelomanos.finderconciertos.exception.ConciertoNoEncontradoException;
import com.memelomanos.finderconciertos.model.Concierto;
import com.memelomanos.finderconciertos.model.ConciertoRequest;
import com.memelomanos.finderconciertos.repository.ConciertoRepository;
import com.memelomanos.finderconciertos.repository.UsuarioRepository;
import com.memelomanos.finderconciertos.model.PaginaConciertosResponse;
import jakarta.persistence.criteria.CriteriaBuilder;
import jakarta.persistence.criteria.Path;
import jakarta.persistence.criteria.Root;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("Servicio de Conciertos (Lógica de Negocio)")
public class ConciertoServiceTest {

    @Mock
    private ConciertoRepository conciertoRepository;

    @Mock
    private UsuarioRepository usuarioRepository;

    private final LocalDate hoy = LocalDate.of(2026, 11, 25);
    private ConciertoService conciertoService;

    @BeforeEach
    void configurarServicio() {
        var reloj = new RelojDePrueba(Instant.parse("2026-11-25T12:00:00Z"));
        conciertoService = new ConciertoService(conciertoRepository, usuarioRepository, reloj);
    }

    @Test
    void buscar_sinFechaInicialFiltraDesdeHoy() {
        comprobarFechaInicial(null, hoy);
    }

    @Test
    void buscar_respetaUnaFechaInicialAnteriorAHoy() {
        LocalDate ayer = hoy.minusDays(1);
        comprobarFechaInicial(ayer, ayer);
    }

    private void comprobarFechaInicial(LocalDate solicitada, LocalDate esperada) {
        @SuppressWarnings("unchecked")
        Root<Concierto> concierto = mock(Root.class);
        @SuppressWarnings("unchecked")
        Path<LocalDate> fecha = mock(Path.class);
        @SuppressWarnings("unchecked")
        Path<Boolean> disponible = mock(Path.class);
        CriteriaBuilder constructor = mock(CriteriaBuilder.class);
        when(concierto.<LocalDate>get("fecha")).thenReturn(fecha);
        when(concierto.<Boolean>get("disponible")).thenReturn(disponible);
        when(conciertoRepository.findAll(any(Specification.class), any(Sort.class)))
                .thenAnswer(consulta -> {
                    Specification<Concierto> filtro = consulta.getArgument(0);
                    filtro.toPredicate(concierto, null, constructor);
                    return List.of();
                });

        conciertoService.buscar(null, null, solicitada, null);

        verify(constructor).greaterThanOrEqualTo(fecha, esperada);
        verify(constructor).isTrue(disponible);
    }

    @Test
    void buscarPorId_LanzaConciertoNoEncontradoException() {
        when(conciertoRepository.findById(99L)).thenReturn(Optional.empty());

        assertThrows(ConciertoNoEncontradoException.class, () -> {
            conciertoService.buscarPorId(99L);
        });
    }

    @Test
    void crear_Exito() {
        ConciertoRequest request = new ConciertoRequest();
        request.setArtista("Coldplay");
        request.setCiudad("Mexico");
        
        Concierto conciertoGuardado = new Concierto();
        conciertoGuardado.setArtista("Coldplay");
        conciertoGuardado.setCiudad("Mexico");

        when(conciertoRepository.save(any(Concierto.class))).thenReturn(conciertoGuardado);

        Concierto resultado = conciertoService.crear(request);

        assertNotNull(resultado);
        assertEquals("Coldplay", resultado.getArtista());
        verify(conciertoRepository, times(1)).save(any(Concierto.class));
    }

    @Test
    void buscarPaginado_DebeRetornarPaginaConMetadatos() {
    Concierto primero = new Concierto();
    primero.setArtista("Coldplay");

    Concierto segundo = new Concierto();
    segundo.setArtista("Queen");

    Pageable solicitud = PageRequest.of(1, 2,
            Sort.by(Sort.Direction.ASC, "fecha")
                    .and(Sort.by(Sort.Direction.ASC, "id")));

    Page<Concierto> pagina = new PageImpl<>(
            List.of(primero, segundo), solicitud, 5);

    when(conciertoRepository.findAll(
            any(Specification.class), any(Pageable.class)))
            .thenReturn(pagina);

    PaginaConciertosResponse resultado =
            conciertoService.buscarPaginado(
                    null, null, null, null, 1, 2);

    assertEquals(1, resultado.pagina());
    assertEquals(2, resultado.tamano());
    assertEquals(5, resultado.totalElementos());
    assertEquals(3, resultado.totalPaginas());
    assertEquals(2, resultado.contenido().size());
    assertEquals("Coldplay", resultado.contenido().get(0).getArtista());
    }

    @Test
    void buscarPaginado_PaginaNegativa_DebeLanzarExcepcion() {
    assertThrows(IllegalArgumentException.class,
            () -> conciertoService.buscarPaginado(
                    null, null, null, null, -1, 20));

    verifyNoInteractions(conciertoRepository);
    }

    @Test
    void buscarPaginado_TamanoMayorA100_DebeLanzarExcepcion() {
    assertThrows(IllegalArgumentException.class,
            () -> conciertoService.buscarPaginado(
                    null, null, null, null, 0, 101));

    verifyNoInteractions(conciertoRepository);
   }

   @Test
    void buscarPaginado_TamanoCero_DebeLanzarExcepcion() {
    assertThrows(IllegalArgumentException.class,
            () -> conciertoService.buscarPaginado(
                    null, null, null, null, 0, 0));

    verifyNoInteractions(conciertoRepository);
   }

    @Test
    @DisplayName("Un concierto creado sin imagen toma la de otro concierto del mismo artista")
    void crear_SinImagen_TomaLaDeOtroConciertoDelArtista() {
        ConciertoRequest request = new ConciertoRequest();
        request.setArtista("Zoé");
        request.setCiudad("Puebla");

        Concierto conImagen = new Concierto("Zoé", LocalDate.of(2027, 1, 10), "CDMX", "Palacio de los Deportes");
        conImagen.setImagenUrl("https://example.com/zoe.jpg");
        when(conciertoRepository.findFirstByArtistaIgnoreCaseAndImagenUrlIsNotNullOrderByIdAsc("Zoé"))
                .thenReturn(Optional.of(conImagen));
        when(conciertoRepository.save(any(Concierto.class))).thenAnswer(invocacion -> invocacion.getArgument(0));

        Concierto resultado = conciertoService.crear(request);

        assertEquals("https://example.com/zoe.jpg", resultado.getImagenUrl());
    }

    @Test
    @DisplayName("Si ningún concierto del artista tiene imagen, el concierto queda sin imagen")
    void crear_SinImagenNiOtroConcierto_QuedaSinImagen() {
        ConciertoRequest request = new ConciertoRequest();
        request.setArtista("Artista Nuevo");

        when(conciertoRepository.findFirstByArtistaIgnoreCaseAndImagenUrlIsNotNullOrderByIdAsc("Artista Nuevo"))
                .thenReturn(Optional.empty());
        when(conciertoRepository.save(any(Concierto.class))).thenAnswer(invocacion -> invocacion.getArgument(0));

        assertNull(conciertoService.crear(request).getImagenUrl());
    }
}
