package com.memelomanos.finderconciertos.repository;

import com.memelomanos.finderconciertos.model.ArtistaUsuario;
import com.memelomanos.finderconciertos.model.OrigenArtista;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface ArtistaUsuarioRepository extends JpaRepository<ArtistaUsuario, Long> {

    List<ArtistaUsuario> findByUsuarioId(Long usuarioId);

    Optional<ArtistaUsuario> findByUsuarioIdAndArtistaAndOrigen(
            Long usuarioId,
            String artista,
            OrigenArtista origen);

    void deleteByUsuarioIdAndArtista(Long usuarioId, String artista);

    void deleteByUsuarioIdAndOrigen(Long usuarioId, OrigenArtista origen);
}
