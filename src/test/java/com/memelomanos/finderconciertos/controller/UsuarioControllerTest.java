package com.memelomanos.finderconciertos.controller;

import org.junit.jupiter.api.DisplayName;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.memelomanos.finderconciertos.model.ArtistaUsuarioResponse;
import com.memelomanos.finderconciertos.model.FavoritoRequest;
import com.memelomanos.finderconciertos.model.LoginRequest;
import com.memelomanos.finderconciertos.model.LoginResponse;
import com.memelomanos.finderconciertos.model.OrigenArtista;
import com.memelomanos.finderconciertos.model.RegistroRequest;
import com.memelomanos.finderconciertos.model.Usuario;
import com.memelomanos.finderconciertos.security.ConfiguracionSeguridad;
import com.memelomanos.finderconciertos.security.JwtService;
import com.memelomanos.finderconciertos.service.ArtistaUsuarioService;
import com.memelomanos.finderconciertos.service.UsuarioService;
import com.memelomanos.finderconciertos.exception.HistorialNoDisponibleException;
import com.memelomanos.finderconciertos.model.ArtistaRecomendacion;
import com.memelomanos.finderconciertos.model.PaginaRecomendacionesResponse;
import com.memelomanos.finderconciertos.service.HistorialArtistasService;
import com.memelomanos.finderconciertos.service.RecomendacionService;

import java.util.List;
import java.util.Set;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;

import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@DisplayName("Controlador de Usuarios (Capa Web)")
@WebMvcTest(UsuarioController.class)
@Import(ConfiguracionSeguridad.class)
@WithMockUser
public class UsuarioControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private UsuarioService usuarioService;

    @MockBean
    private ArtistaUsuarioService artistaUsuarioService;

    @MockBean
    private JwtService jwtService;

    @MockBean
    private RecomendacionService recomendacionService;

    @MockBean
    private HistorialArtistasService historialArtistasService;

    @Autowired
    private ObjectMapper objectMapper;

    private Usuario usuarioMock;

    private org.springframework.test.web.servlet.request.RequestPostProcessor como(Long id, String rol) {
        return org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors
                .authentication(new org.springframework.security.authentication.UsernamePasswordAuthenticationToken(
                        new com.memelomanos.finderconciertos.security.UsuarioAutenticado(id, "test@correo.com"),
                        null,
                        java.util.List.of(new org.springframework.security.core.authority.SimpleGrantedAuthority("ROLE_" + rol))));
    }

    @BeforeEach
    void setUp() {
        usuarioMock = new Usuario("Test User", "test@correo.com");
    }

    @Test
    @DisplayName("Debe retornar 201 Created al registrar usuario")
    void registrarUsuario_DebeRetornarCreated() throws Exception {
        RegistroRequest request = new RegistroRequest();
        request.setNombre("Test User");
        request.setCorreo("test@correo.com");
        request.setPassword("password123");

        when(usuarioService.registrarUsuario(anyString(), anyString(), anyString())).thenReturn(usuarioMock);

        mockMvc.perform(post("/api/v1/usuarios/registro")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.nombre").value("Test User"))
                .andExpect(jsonPath("$.correo").value("test@correo.com"));
    }

    @Test
    @DisplayName("Debe retornar 200 OK y token al hacer login")
    void login_DebeRetornarOkYToken() throws Exception {
        LoginRequest request = new LoginRequest("test@correo.com", "password123");
        when(usuarioService.login("test@correo.com", "password123"))
                .thenReturn(new LoginResponse("dummy-jwt-token"));

        mockMvc.perform(post("/api/v1/usuarios/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.token").value("dummy-jwt-token"));
    }

    @Test
    @DisplayName("Debe retornar 200 OK al agregar un favorito")
    void agregarFavorito_DebeRetornarOk() throws Exception {
        FavoritoRequest request = new FavoritoRequest();
        request.setUsuarioId(1L);
        request.setConciertoId(10L);

        when(usuarioService.agregarFavorito(anyLong(), anyLong())).thenReturn(usuarioMock);

        mockMvc.perform(post("/api/v1/usuarios/favoritos")
                .with(como(1L, "USUARIO"))
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.nombre").value("Test User"));
    }

    @Test
    @DisplayName("Debe retornar 204 No Content al eliminar usuario")
    void eliminarUsuario_DebeRetornarNoContent() throws Exception {
        doNothing().when(usuarioService).eliminarUsuario(1L);

        mockMvc.perform(delete("/api/v1/usuarios/1")
                .with(como(1L, "USUARIO")))
                .andExpect(status().isNoContent());
        
        verify(usuarioService, times(1)).eliminarUsuario(1L);
    }

    @Test
    @DisplayName("Debe retornar 400 Bad Request si el correo tiene un formato inválido")
    void registrarUsuario_CorreoInvalido_RetornaBadRequest() throws Exception {
        RegistroRequest request = new RegistroRequest();
        request.setNombre("Juan Perez");
        request.setCorreo("correo fake 1234");
        request.setPassword("password123");

        mockMvc.perform(post("/api/v1/usuarios/registro")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isBadRequest());

        verify(usuarioService, never()).registrarUsuario(anyString(), anyString(), anyString());
    }

    @Test
    @DisplayName("Debe retornar 400 si el correo del perfil es inválido")
    void obtenerPerfil_CorreoInvalido_RetornaBadRequest() throws Exception {
        mockMvc.perform(get("/api/v1/usuarios/perfil")
                .param("correo", "esto-no-es-correo"))
                .andExpect(status().isBadRequest());

        verify(usuarioService, never()).buscarPerfilPorCorreo(anyString());
    }

    @Test
    @DisplayName("Debe retornar 400 Bad Request si faltan datos obligatorios (ej. Nombre)")
    void registrarUsuario_FaltaNombre_RetornaBadRequest() throws Exception {
        RegistroRequest request = new RegistroRequest();
        request.setNombre("");
        request.setCorreo("juan@correo.com");
        request.setPassword("password123");

        mockMvc.perform(post("/api/v1/usuarios/registro")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isBadRequest());

        verify(usuarioService, never()).registrarUsuario(anyString(), anyString(), anyString());
    }

    @Test
    @DisplayName("Debe retornar 400 Bad Request si la contraseña tiene menos de 8 caracteres")
    void registrarUsuario_PasswordCorta_RetornaBadRequest() throws Exception {
        RegistroRequest request = new RegistroRequest();
        request.setNombre("Juan Perez");
        request.setCorreo("juan@correo.com");
        request.setPassword("123");

        mockMvc.perform(post("/api/v1/usuarios/registro")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isBadRequest());

        verify(usuarioService, never()).registrarUsuario(anyString(), anyString(), anyString());
    }

   @Test
    @DisplayName("Debe retornar 503 cuando el historial no está disponible")
    void obtenerRecomendaciones_SinHistorialDisponible_Retorna503() throws Exception {

    ReflectionTestUtils.setField(usuarioMock, "id", 1L);

    when(usuarioService.buscarPerfilPorCorreo(anyString()))
            .thenReturn(usuarioMock);

    when(historialArtistasService.obtenerArtistasEscuchados(1L))
            .thenThrow(new HistorialNoDisponibleException(
                    "El historial de artistas todavía no está disponible."));

    mockMvc.perform(get("/api/v1/usuarios/me/conciertos-recomendados"))
            .andExpect(status().isServiceUnavailable())
            .andExpect(jsonPath("$.mensaje").exists());
    }
    @Test
    @DisplayName("Debe retornar 400 si la página es negativa")
    void obtenerRecomendaciones_PaginaNegativa_RetornaBadRequest() throws Exception {
    mockMvc.perform(get("/api/v1/usuarios/me/conciertos-recomendados")
                    .param("pagina", "-1"))
            .andExpect(status().isBadRequest());

    verifyNoInteractions(recomendacionService);
    }

    @Test
    @DisplayName("Debe retornar 200 al obtener recomendaciones")
    void obtenerRecomendaciones_ConHistorial_RetornaOk() throws Exception {

    ReflectionTestUtils.setField(usuarioMock, "id", 1L);

    when(usuarioService.buscarPerfilPorCorreo(anyString()))
            .thenReturn(usuarioMock);

    when(historialArtistasService.obtenerArtistasEscuchados(1L))
            .thenReturn(List.of(
                    new ArtistaRecomendacion("Zoé", 1.0, null, false)
            ));

    when(usuarioService.obtenerIdsFavoritosPorCorreo(anyString()))
            .thenReturn(Set.of());

    PaginaRecomendacionesResponse respuesta =
            new PaginaRecomendacionesResponse(
                    List.of(),
                    0,
                    10,
                    0,
                    0,
                    false
            );

    when(recomendacionService.recomendarParaUsuario(
            anyList(),
            nullable(String.class),
            nullable(java.time.LocalDate.class),
            nullable(java.time.LocalDate.class),
            anySet(),
            eq(0),
            eq(10)
    )).thenReturn(respuesta);

    mockMvc.perform(get("/api/v1/usuarios/me/conciertos-recomendados"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.sinHistorial").value(false))
            .andExpect(jsonPath("$.pagina").value(0))
            .andExpect(jsonPath("$.tamano").value(10))
            .andExpect(jsonPath("$.contenido").isArray());
    }
    
    @Test
    @DisplayName("Debe retornar 403 al eliminar a otro usuario")
    void eliminarUsuario_OtroUsuario_RetornaForbidden() throws Exception {
        mockMvc.perform(delete("/api/v1/usuarios/2")
                .with(como(1L, "USUARIO")))
                .andExpect(status().isForbidden());

        verify(usuarioService, times(0)).eliminarUsuario(2L);
    }

    @Test
    @DisplayName("Debe retornar 403 al agregar un favorito a otro usuario")
    void agregarFavorito_OtroUsuario_RetornaForbidden() throws Exception {
        FavoritoRequest request = new FavoritoRequest();
        request.setUsuarioId(2L);
        request.setConciertoId(10L);

        mockMvc.perform(post("/api/v1/usuarios/favoritos")
                .with(como(1L, "USUARIO"))
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isForbidden());

        verify(usuarioService, times(0)).agregarFavorito(2L, 10L);
    }

    @Test
    @DisplayName("Un ADMIN puede eliminar a otro usuario")
    void eliminarUsuario_Admin_RetornaNoContent() throws Exception {
        mockMvc.perform(delete("/api/v1/usuarios/2")
                .with(como(1L, "ADMIN")))
                .andExpect(status().isNoContent());

        verify(usuarioService, times(1)).eliminarUsuario(2L);
    }

    @Test
    @DisplayName("/me/favoritos usa el id del token")
    void misFavoritos_UsaIdDelToken() throws Exception {
        mockMvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders
                .get("/api/v1/usuarios/me/favoritos")
                .with(como(1L, "USUARIO")))
                .andExpect(status().isOk());

        verify(usuarioService, times(1)).obtenerFavoritos(1L);
    }

    @Test
    @DisplayName("GET/POST/DELETE /usuarios/me/artistas usa el id del token")
    void gestionarMisArtistas_UsaIdDelToken() throws Exception {
        ArtistaUsuarioResponse zoe = new ArtistaUsuarioResponse(
                "Zoé", List.of(OrigenArtista.MANUAL), 0, 1.0);
        when(artistaUsuarioService.listarArtistas(7L)).thenReturn(List.of(zoe));
        when(artistaUsuarioService.agregarManual(7L, "Zoé")).thenReturn(zoe);

        mockMvc.perform(get("/api/v1/usuarios/me/artistas").with(como(7L, "USUARIO")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].nombre").value("Zoé"))
                .andExpect(jsonPath("$[0].peso").value(1.0));

        mockMvc.perform(post("/api/v1/usuarios/me/artistas")
                .with(como(7L, "USUARIO"))
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"nombre\":\"Zoé\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.nombre").value("Zoé"));

        mockMvc.perform(delete("/api/v1/usuarios/me/artistas")
                .with(como(7L, "USUARIO"))
                .param("nombre", "AC/DC"))
                .andExpect(status().isNoContent());

        verify(artistaUsuarioService).eliminarArtista(7L, "AC/DC");
    }

    @Test
    @DisplayName("POST /usuarios/me/artistas devuelve 400 si el nombre está vacío")
    void agregarMiArtista_NombreVacio_RetornaBadRequest() throws Exception {
        mockMvc.perform(post("/api/v1/usuarios/me/artistas")
                .with(como(7L, "USUARIO"))
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"nombre\":\"   \"}"))
                .andExpect(status().isBadRequest());

        verify(artistaUsuarioService, never()).agregarManual(anyLong(), anyString());
    }

    @Test
    @DisplayName("GET /usuarios/me/artistas-top aplica límite por defecto y devuelve 400 si es inválido")
    void obtenerMisArtistasTop_LimiteDefectoYValidacion() throws Exception {
        when(artistaUsuarioService.obtenerArtistasTop(7L, ArtistaUsuarioService.LIMITE_DEFECTO))
                .thenReturn(List.of());
        when(artistaUsuarioService.obtenerArtistasTop(7L, 0))
                .thenThrow(new IllegalArgumentException("Límite fuera de rango"));

        mockMvc.perform(get("/api/v1/usuarios/me/artistas-top").with(como(7L, "USUARIO")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isEmpty());

        mockMvc.perform(get("/api/v1/usuarios/me/artistas-top")
                .with(como(7L, "USUARIO"))
                .param("limite", "0"))
                .andExpect(status().isBadRequest());
    }
}
