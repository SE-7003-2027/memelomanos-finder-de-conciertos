
package com.memelomanos.finderconciertos.service;

import com.memelomanos.finderconciertos.repository.ConciertoSpecifications;
import com.memelomanos.finderconciertos.exception.ConciertoNoEncontradoException;
import com.memelomanos.finderconciertos.model.Concierto;
import com.memelomanos.finderconciertos.model.ConciertoRequest;
import com.memelomanos.finderconciertos.model.PaginaConciertosResponse;
import com.memelomanos.finderconciertos.model.Usuario;
import com.memelomanos.finderconciertos.repository.ConciertoRepository;
import com.memelomanos.finderconciertos.repository.UsuarioRepository;

import java.util.List;
import java.util.Objects;
import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneId;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ConciertoService {

    private final ConciertoRepository conciertoRepository;
    private final UsuarioRepository usuarioRepository;
    private final Clock reloj;

    @Autowired
    public ConciertoService(ConciertoRepository conciertoRepository,
                            UsuarioRepository usuarioRepository) {
        this(conciertoRepository, usuarioRepository,
                Clock.system(ZoneId.of("America/Mexico_City")));
    }

    ConciertoService(ConciertoRepository conciertoRepository,
                     UsuarioRepository usuarioRepository, Clock reloj) {
        this.conciertoRepository = conciertoRepository;
        this.usuarioRepository = usuarioRepository;
        this.reloj = reloj;
    }

    @Transactional(readOnly = true)
    public List<Concierto> buscarPorArtista(String artista) {
        return buscar(artista, null, null, null);
    }

    @Transactional(readOnly = true)
    public List<Concierto> buscar(
            String artista,
            String ciudad,
            LocalDate fechaDesde,
            LocalDate fechaHasta) {

        Specification<Concierto> filtros =
                construirFiltros(artista, ciudad, fechaDesde, fechaHasta);

        return conciertoRepository.findAll(
                filtros,
                Sort.by(Sort.Direction.ASC, "fecha")
                        .and(Sort.by(Sort.Direction.ASC, "id")));
    }

    @Transactional(readOnly = true)
    public PaginaConciertosResponse buscarPaginado(
            String artista,
            String ciudad,
            LocalDate fechaDesde,
            LocalDate fechaHasta,
            Concierto.Tipo tipo,
            int pagina,
            int tamano) {

        if (pagina < 0) {
            throw new IllegalArgumentException(
                    "La pagina no puede ser negativa");
        }

        if (tamano < 1 || tamano > 100) {
            throw new IllegalArgumentException(
                    "El tamano debe estar entre 1 y 100");
        }

        Specification<Concierto> filtros =
                construirFiltros(artista, ciudad, fechaDesde, fechaHasta);

        if (tipo != null) {
            filtros = filtros.and(ConciertoSpecifications.porTipo(tipo));
        }

        PageRequest solicitud = PageRequest.of(
                pagina,
                tamano,
                Sort.by(Sort.Direction.ASC, "fecha")
                        .and(Sort.by(Sort.Direction.ASC, "id")));

        Page<Concierto> resultados =
                conciertoRepository.findAll(filtros, solicitud);

        return new PaginaConciertosResponse(
                resultados.getContent(),
                resultados.getNumber(),
                resultados.getSize(),
                resultados.getTotalElements(),
                resultados.getTotalPages());
    }

    private Specification<Concierto> construirFiltros(
            String artista,
            String ciudad,
            LocalDate fechaDesde,
            LocalDate fechaHasta) {

        LocalDate inicio = fechaDesde != null
                ? fechaDesde
                : LocalDate.now(reloj);

        Specification<Concierto> filtros =
                ConciertoSpecifications.desdeFecha(inicio)
                        .and((concierto, consulta, constructor) ->
                                constructor.isTrue(
                                        concierto.get("disponible")));

        if (artista != null && !artista.isBlank()) {
            filtros = filtros.and(
                    ConciertoSpecifications.porArtista(artista));
        }

        if (ciudad != null && !ciudad.isBlank()) {
            filtros = filtros.and(
                    ConciertoSpecifications.porCiudad(ciudad));
        }

        if (fechaHasta != null) {
            filtros = filtros.and(
                    ConciertoSpecifications.hastaFecha(fechaHasta));
        }

        return filtros;
    }

    @Transactional(readOnly = true)
    public Concierto buscarPorId(Long id) {
        return conciertoRepository.findById(id)
                .orElseThrow(() -> new ConciertoNoEncontradoException(
                        "Concierto no encontrado"));
    }

    @Transactional
    public Concierto crear(ConciertoRequest request) {
        Concierto concierto = new Concierto();
        copiarDatos(request, concierto);
        return conciertoRepository.save(concierto);
    }

    @Transactional
    public Concierto actualizar(Long id, ConciertoRequest request) {
        Concierto concierto = buscarPorId(id);
        copiarDatos(request, concierto);
        return conciertoRepository.save(concierto);
    }

    @Transactional
    public void eliminar(Long id) {
        Concierto concierto = buscarPorId(id);
        List<Usuario> usuarios = usuarioRepository.findUsuariosConFavorito(id);

        for (Usuario usuario : usuarios) {
            usuario.getFavoritos().removeIf(
                    favorito -> Objects.equals(favorito.getId(), id));
        }

        usuarioRepository.saveAll(usuarios);
        usuarioRepository.flush();
        conciertoRepository.delete(concierto);
    }

    private void copiarDatos(ConciertoRequest request, Concierto concierto) {
        concierto.setArtista(request.getArtista());
        concierto.setFecha(request.getFecha());
        concierto.setCiudad(request.getCiudad());
        concierto.setLugar(request.getLugar());
        concierto.setSoundcloudUrl(request.getSoundcloudUrl());

        // Los clientes anteriores no envían el tipo ni el cartel al editar.
        if (request.getTipo() != null) {
            concierto.setTipo(request.getTipo());
        }
        if (concierto.getTipo() == Concierto.Tipo.CONCIERTO) {
            concierto.getArtistas().clear();
        } else if (request.getArtistas() != null) {
            concierto.getArtistas().clear();
            for (String artista : request.getArtistas()) {
                String nombre = artista.strip();
                if (!concierto.getArtistas().contains(nombre)) {
                    concierto.getArtistas().add(nombre);
                }
            }
        }
    }
}
