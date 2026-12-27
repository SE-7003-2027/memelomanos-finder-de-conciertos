
package com.memelomanos.finderconciertos.controller;

import com.memelomanos.finderconciertos.exception.HistorialNoDisponibleException;
import com.memelomanos.finderconciertos.model.ArtistaRecomendacion;
import com.memelomanos.finderconciertos.model.Concierto;
import com.memelomanos.finderconciertos.model.FavoritoRequest;
import com.memelomanos.finderconciertos.model.LoginRequest;
import com.memelomanos.finderconciertos.model.LoginResponse;
import com.memelomanos.finderconciertos.model.PaginaRecomendacionesResponse;
import com.memelomanos.finderconciertos.model.RegistroRequest;
import com.memelomanos.finderconciertos.model.Usuario;
import com.memelomanos.finderconciertos.service.HistorialArtistasService;
import com.memelomanos.finderconciertos.service.RecomendacionService;
import com.memelomanos.finderconciertos.service.UsuarioService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.List;
import java.util.Set;

@Validated
@RestController
public class UsuarioController {

    private final UsuarioService usuarioService;
    private final RecomendacionService recomendacionService;
    private final ObjectProvider<HistorialArtistasService> historialArtistasServiceProvider;

    @Autowired
    public UsuarioController(
            UsuarioService usuarioService,
            RecomendacionService recomendacionService,
            ObjectProvider<HistorialArtistasService> historialArtistasServiceProvider) {
        this.usuarioService = usuarioService;
        this.recomendacionService = recomendacionService;
        this.historialArtistasServiceProvider = historialArtistasServiceProvider;
    }

    @PostMapping("/usuarios/registro")
    @ResponseStatus(HttpStatus.CREATED)
    public Usuario registrarUsuario(@Valid @RequestBody RegistroRequest request) {
        return usuarioService.registrarUsuario(
                request.getNombre(), request.getCorreo(), request.getPassword());
    }

    @PostMapping("/usuarios/login")
    public LoginResponse login(@Valid @RequestBody LoginRequest request) {
        return usuarioService.login(request.getCorreo(), request.getPassword());
    }

    @GetMapping("/usuarios/perfil")
    public Usuario obtenerPerfil(
            @RequestParam
            @Email(message = "El correo no es válido")
            String correo) {
        return usuarioService.buscarPerfilPorCorreo(correo);
    }

    @PostMapping("/usuarios/favoritos")
    public Usuario agregarFavorito(@Valid @RequestBody FavoritoRequest request) {
        return usuarioService.agregarFavorito(
                request.getUsuarioId(), request.getConciertoId());
    }

    @GetMapping("/usuarios/{id}")
    public Usuario obtenerUsuario(@PathVariable Long id) {
        return usuarioService.buscarUsuarioPorId(id);
    }

    @PutMapping("/usuarios/{id}")
    public Usuario actualizarUsuario(
            @PathVariable Long id,
            @Valid @RequestBody RegistroRequest request) {
        return usuarioService.actualizarUsuario(
                id, request.getNombre(), request.getCorreo());
    }

    @DeleteMapping("/usuarios/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void eliminarUsuario(@PathVariable Long id) {
        usuarioService.eliminarUsuario(id);
    }

    @GetMapping("/usuarios/{id}/favoritos")
    public List<Concierto> obtenerFavoritos(@PathVariable Long id) {
        return usuarioService.obtenerFavoritos(id);
    }

    @DeleteMapping("/usuarios/{id}/favoritos/{conciertoId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void quitarFavorito(
            @PathVariable Long id,
            @PathVariable Long conciertoId) {
        usuarioService.quitarFavorito(id, conciertoId);
    }

    @GetMapping("/usuarios/me/conciertos-recomendados")
    public PaginaRecomendacionesResponse obtenerConciertosRecomendados(
            Authentication authentication,
            @RequestParam(required = false) String ciudad,
            @RequestParam(required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
            LocalDate fechaDesde,
            @RequestParam(required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
            LocalDate fechaHasta,
            @RequestParam(defaultValue = "0")
            @Min(0) int pagina,
            @RequestParam(defaultValue = "10")
            @Min(1) @Max(100) int tamano) {

        HistorialArtistasService historialService =
                historialArtistasServiceProvider.getIfAvailable();

        if (historialService == null) {
            throw new HistorialNoDisponibleException(
                    "El historial de artistas todavía no está disponible.");
        }

        String correo = authentication.getName();

        Usuario usuario = usuarioService.buscarPerfilPorCorreo(correo);

        List<ArtistaRecomendacion> artistas =
                historialService.obtenerArtistasEscuchados(usuario.getId());

        Set<Long> favoritos =
                usuarioService.obtenerIdsFavoritosPorCorreo(correo);

        return recomendacionService.recomendarParaUsuario(
                artistas,
                ciudad,
                fechaDesde,
                fechaHasta,
                favoritos,
                pagina,
                tamano);
    }
}
