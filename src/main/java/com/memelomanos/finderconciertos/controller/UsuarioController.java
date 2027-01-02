package com.memelomanos.finderconciertos.controller;

import com.memelomanos.finderconciertos.model.AgregarArtistaRequest;
import com.memelomanos.finderconciertos.model.ArtistaUsuarioResponse;
import com.memelomanos.finderconciertos.model.Concierto;
import com.memelomanos.finderconciertos.model.FavoritoRequest;
import com.memelomanos.finderconciertos.model.LoginRequest;
import com.memelomanos.finderconciertos.model.LoginResponse;
import com.memelomanos.finderconciertos.model.RegistroRequest;
import com.memelomanos.finderconciertos.model.Usuario;
import com.memelomanos.finderconciertos.security.UsuarioAutenticado;
import com.memelomanos.finderconciertos.service.ArtistaUsuarioService;
import com.memelomanos.finderconciertos.service.UsuarioService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import org.springframework.validation.annotation.Validated;

import java.util.List;

@Validated
@RestController
public class UsuarioController {

    private final UsuarioService usuarioService;
    private final ArtistaUsuarioService artistaUsuarioService;

    @Autowired
    public UsuarioController(
            UsuarioService usuarioService,
            ArtistaUsuarioService artistaUsuarioService) {
        this.usuarioService = usuarioService;
        this.artistaUsuarioService = artistaUsuarioService;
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
            String correo,
            Authentication auth) {
        Usuario usuario = usuarioService.buscarPerfilPorCorreo(correo);
        verificarAcceso(usuario.getId(), auth);
        return usuario;
    }

    @PostMapping("/usuarios/favoritos")
    public Usuario agregarFavorito(
            @Valid @RequestBody FavoritoRequest request,
            Authentication auth) {
        verificarAcceso(request.getUsuarioId(), auth);
        return usuarioService.agregarFavorito(
                request.getUsuarioId(), request.getConciertoId());
    }

    @GetMapping("/usuarios/{id}")
    public Usuario obtenerUsuario(@PathVariable Long id, Authentication auth) {
        verificarAcceso(id, auth);
        return usuarioService.buscarUsuarioPorId(id);
    }

    @PutMapping("/usuarios/{id}")
    public Usuario actualizarUsuario(
            @PathVariable Long id,
            @Valid @RequestBody RegistroRequest request,
            Authentication auth) {
        verificarAcceso(id, auth);
        return usuarioService.actualizarUsuario(
                id, request.getNombre(), request.getCorreo());
    }

    @DeleteMapping("/usuarios/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void eliminarUsuario(@PathVariable Long id, Authentication auth) {
        verificarAcceso(id, auth);
        usuarioService.eliminarUsuario(id);
    }

    @GetMapping("/usuarios/{id}/favoritos")
    public List<Concierto> obtenerFavoritos(@PathVariable Long id, Authentication auth) {
        verificarAcceso(id, auth);
        return usuarioService.obtenerFavoritos(id);
    }

    @DeleteMapping("/usuarios/{id}/favoritos/{conciertoId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void quitarFavorito(
            @PathVariable Long id,
            @PathVariable Long conciertoId,
            Authentication auth) {
        verificarAcceso(id, auth);
        usuarioService.quitarFavorito(id, conciertoId);
    }

    @GetMapping("/usuarios/me/favoritos")
    public List<Concierto> obtenerMisFavoritos(
            @AuthenticationPrincipal UsuarioAutenticado yo) {
        return usuarioService.obtenerFavoritos(yo.id());
    }

    @PostMapping("/usuarios/me/favoritos")
    public Usuario agregarMiFavorito(
            @Valid @RequestBody MiFavoritoRequest request,
            @AuthenticationPrincipal UsuarioAutenticado yo) {
        return usuarioService.agregarFavorito(yo.id(), request.conciertoId());
    }

    @DeleteMapping("/usuarios/me/favoritos/{conciertoId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void quitarMiFavorito(
            @PathVariable Long conciertoId,
            @AuthenticationPrincipal UsuarioAutenticado yo) {
        usuarioService.quitarFavorito(yo.id(), conciertoId);
    }

    @GetMapping("/usuarios/me/artistas")
    public List<ArtistaUsuarioResponse> listarMisArtistas(
            @AuthenticationPrincipal UsuarioAutenticado yo) {
        return artistaUsuarioService.listarArtistas(yo.id());
    }

    @PostMapping("/usuarios/me/artistas")
    @ResponseStatus(HttpStatus.CREATED)
    public ArtistaUsuarioResponse agregarMiArtista(
            @Valid @RequestBody AgregarArtistaRequest request,
            @AuthenticationPrincipal UsuarioAutenticado yo) {
        return artistaUsuarioService.agregarManual(yo.id(), request.nombre());
    }

    @DeleteMapping("/usuarios/me/artistas")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void eliminarMiArtista(
            @RequestParam String nombre,
            @AuthenticationPrincipal UsuarioAutenticado yo) {
        artistaUsuarioService.eliminarArtista(yo.id(), nombre);
    }

    @GetMapping("/usuarios/me/artistas-top")
    public List<ArtistaUsuarioResponse> obtenerMisArtistasTop(
            @RequestParam(defaultValue = "" + ArtistaUsuarioService.LIMITE_DEFECTO) int limite,
            @AuthenticationPrincipal UsuarioAutenticado yo) {
        return artistaUsuarioService.obtenerArtistasTop(yo.id(), limite);
    }

    public record MiFavoritoRequest(
            @jakarta.validation.constraints.NotNull Long conciertoId) {
    }

    private void verificarAcceso(Long id, Authentication auth) {
        boolean esAdmin = auth.getAuthorities().stream()
                .anyMatch(a -> "ROLE_ADMIN".equals(a.getAuthority()));
        boolean esDueno = auth.getPrincipal() instanceof UsuarioAutenticado usuario
                && id != null && id.equals(usuario.id());

        if (!esAdmin && !esDueno) {
            throw new AccessDeniedException("No tienes permiso para acceder a este usuario");
        }
    }
}
