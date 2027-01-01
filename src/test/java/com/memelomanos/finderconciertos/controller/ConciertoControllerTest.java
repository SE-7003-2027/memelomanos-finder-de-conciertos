package com.memelomanos.finderconciertos.controller;

import org.junit.jupiter.api.DisplayName;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.memelomanos.finderconciertos.integracion.superboletos.SuperboletosProveedor;
import com.memelomanos.finderconciertos.integracion.viagogo.ViagogoProveedor;
import com.memelomanos.finderconciertos.model.PaginaConciertosResponse;
import com.memelomanos.finderconciertos.model.Concierto;
import com.memelomanos.finderconciertos.model.OpcionCompra;
import com.memelomanos.finderconciertos.security.ConfiguracionSeguridad;
import com.memelomanos.finderconciertos.security.JwtService;
import com.memelomanos.finderconciertos.service.ConciertoService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.util.List;
import java.time.LocalDate;

import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(ConciertoController.class)
@Import(ConfiguracionSeguridad.class)
@WithMockUser
@DisplayName("Controlador de Conciertos (Capa Web)")
public class ConciertoControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private ConciertoService conciertoService;

    @MockBean
    private JwtService jwtService;

    @MockBean
    private SuperboletosProveedor superboletosProveedor;

    @MockBean
    private ViagogoProveedor viagogoProveedor;

    @Autowired
    private ObjectMapper objectMapper;

    private Concierto conciertoMock;

    @BeforeEach
    void setUp() {
        conciertoMock = new Concierto();
        conciertoMock.setArtista("Coldplay");
        conciertoMock.setCiudad("Mexico");
    }

    @Test
    void buscar_DebeRetornarPrimeraPaginaDe20() throws Exception {
    PaginaConciertosResponse respuesta = new PaginaConciertosResponse(
            List.of(conciertoMock),
            0,
            20,
            1,
            1
    );

    when(conciertoService.buscarPaginado(
            null, null, null, null, null, 0, 20))
            .thenReturn(respuesta);

    mockMvc.perform(get("/api/v1/conciertos"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.pagina").value(0))
            .andExpect(jsonPath("$.tamano").value(20))
            .andExpect(jsonPath("$.totalElementos").value(1))
            .andExpect(jsonPath("$.totalPaginas").value(1))
            .andExpect(jsonPath("$.contenido[0].artista").value("Coldplay"));
    }

    @Test
    void buscarFiltraFestivalesPorTipo() throws Exception {
        conciertoMock.setTipo(Concierto.Tipo.FESTIVAL);
        when(conciertoService.buscarPaginado(null, null, null, null, Concierto.Tipo.FESTIVAL, 0, 20))
                .thenReturn(new PaginaConciertosResponse(List.of(conciertoMock), 0, 20, 1, 1));

        mockMvc.perform(get("/api/v1/conciertos").param("tipo", "FESTIVAL"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.contenido[0].tipo").value("FESTIVAL"));
    }

    @Test
    void buscarRechazaUnTipoInvalido() throws Exception {
        mockMvc.perform(get("/api/v1/conciertos").param("tipo", "INVALIDO"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.mensaje").value("El tipo debe ser CONCIERTO o FESTIVAL"));
        verifyNoInteractions(conciertoService);
    }

    @Test
    void buscarPorId_DebeRetornarOkConOpcionesDeCompra() throws Exception {
        conciertoMock.agregarOpcionCompra(new OpcionCompra(
                "TICKETMASTER", "https://ticketmaster.example/coldplay", new BigDecimal("1200.00"), false
        ));
        conciertoMock.agregarOpcionCompra(new OpcionCompra(
                "VIAGOGO", "https://viagogo.example/coldplay", new BigDecimal("1850.00"), true
        ));
        when(conciertoService.buscarPorId(1L)).thenReturn(conciertoMock);

        mockMvc.perform(get("/api/v1/conciertos/1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.artista").value("Coldplay"))
                .andExpect(jsonPath("$.opcionesCompra.length()").value(2))
                .andExpect(jsonPath("$.opcionesCompra[0].fuente").value("TICKETMASTER"))
                .andExpect(jsonPath("$.opcionesCompra[0].url").value("https://ticketmaster.example/coldplay"))
                .andExpect(jsonPath("$.opcionesCompra[0].precioMinimo").value(1200.00))
                .andExpect(jsonPath("$.opcionesCompra[0].esReventa").value(false))
                .andExpect(jsonPath("$.opcionesCompra[1].fuente").value("VIAGOGO"))
                .andExpect(jsonPath("$.opcionesCompra[1].esReventa").value(true));
    }

    @Test
    @WithMockUser(roles = "ADMIN")
    void eliminar_DebeRetornarNoContent() throws Exception {
        doNothing().when(conciertoService).eliminar(1L);

        mockMvc.perform(delete("/api/v1/conciertos/1"))
                .andExpect(status().isNoContent());

        verify(conciertoService, times(1)).eliminar(1L);
    }

    @Test
    void buscar_ConFechaDesde_DebeRetornarOk() throws Exception {
    Concierto concierto = new Concierto();
    concierto.setArtista("Bad Bunny");
    concierto.setFecha(LocalDate.of(2026, 12, 10));

    PaginaConciertosResponse respuesta = new PaginaConciertosResponse(
            List.of(concierto),
            0,
            20,
            1,
            1
    );

    when(conciertoService.buscarPaginado(
            null, null, LocalDate.of(2026, 12, 1), null, null, 0, 20))
            .thenReturn(respuesta);

    mockMvc.perform(get("/api/v1/conciertos")
            .param("fechaDesde", "2026-12-01"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.contenido[0].artista").value("Bad Bunny"))
            .andExpect(jsonPath("$.pagina").value(0));
    }

    @Test
    void buscar_FechaInvalida_DebeRetornarBadRequest() throws Exception {
    mockMvc.perform(get("/api/v1/conciertos")
            .param("fechaDesde", "2026-13-40"))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.status").value(400))
            .andExpect(jsonPath("$.mensaje")
                    .value("El parámetro 'fechaDesde' debe ser una fecha válida con formato YYYY-MM-DD"));
    }

    @Test
    void buscarEnSuperboletos_DebeRetornarUrl() throws Exception {
    when(conciertoService.buscarPorId(1L)).thenReturn(conciertoMock);

    when(superboletosProveedor.generarUrlBusqueda("Coldplay"))
            .thenReturn("https://www.superboletos.com/busqueda?query=Coldplay");

    mockMvc.perform(get("/api/v1/conciertos/1/superboletos"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.urlBusqueda")
                    .value("https://www.superboletos.com/busqueda?query=Coldplay"));
}

    @Test
    void buscarEnViagogo_DebeRetornarUrl() throws Exception {
        when(conciertoService.buscarPorId(1L)).thenReturn(conciertoMock);

        when(viagogoProveedor.generarUrlBusqueda("Coldplay"))
                .thenReturn("https://www.viagogo.com.mx/secure/Search?q=Coldplay");

        mockMvc.perform(get("/api/v1/conciertos/1/viagogo"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.urlBusqueda")
                        .value("https://www.viagogo.com.mx/secure/Search?q=Coldplay"));
    }

    @Test
    void buscar_ConPaginacionPersonalizada_DebeRetornarOk() throws Exception {
    PaginaConciertosResponse respuesta = new PaginaConciertosResponse(
            List.of(conciertoMock), 2, 10, 25, 3);

    when(conciertoService.buscarPaginado(
            null, null, null, null, null, 2, 10))
            .thenReturn(respuesta);

    mockMvc.perform(get("/api/v1/conciertos")
            .param("pagina", "2")
            .param("tamano", "10"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.pagina").value(2))
            .andExpect(jsonPath("$.tamano").value(10))
            .andExpect(jsonPath("$.totalElementos").value(25))
            .andExpect(jsonPath("$.totalPaginas").value(3));
    }

    @Test
    void buscar_PaginaNegativa_DebeRetornarBadRequest() throws Exception {
    mockMvc.perform(get("/api/v1/conciertos")
            .param("pagina", "-1"))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.status").value(400));
     }

    @Test
    void buscar_TamanoMayorA100_DebeRetornarBadRequest() throws Exception {
    mockMvc.perform(get("/api/v1/conciertos")
            .param("tamano", "101"))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.status").value(400));
    }

    @Test
    void buscar_TamanoCero_DebeRetornarBadRequest() throws Exception {
    mockMvc.perform(get("/api/v1/conciertos")
            .param("tamano", "0"))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.status").value(400));
    }

}