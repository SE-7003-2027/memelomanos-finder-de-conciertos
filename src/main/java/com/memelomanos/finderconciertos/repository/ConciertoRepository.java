package com.memelomanos.finderconciertos.repository;

import com.memelomanos.finderconciertos.model.Concierto;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

public interface ConciertoRepository extends
        JpaRepository<Concierto, Long>,
        JpaSpecificationExecutor<Concierto> {

    List<Concierto> findByArtistaContainingIgnoreCase(String artista);

    List<Concierto> findByCiudadContainingIgnoreCase(String ciudad);

    List<Concierto> findByArtistaContainingIgnoreCaseAndCiudadContainingIgnoreCase(
            String artista, String ciudad);

    // Perfil de SoundCloud capturado a mano para un artista (ADR-005).
    Optional<Concierto> findFirstByArtistaIgnoreCaseAndSoundcloudUrlIsNotNull(String artista);

    Optional<Concierto> findByFuenteAndIdExterno(String fuente, String idExterno);

    List<Concierto> findByFuenteAndDisponibleTrueAndFechaGreaterThanEqual(String fuente, LocalDate fecha);

    List<Concierto> findByFecha(LocalDate fecha);

    // Imagen de otro concierto del mismo artista, para conciertos que no traen una.
    Optional<Concierto> findFirstByArtistaIgnoreCaseAndImagenUrlIsNotNullOrderByIdAsc(String artista);

    /**
     * A cada concierto sin imagen le pone la de otro concierto del mismo
     * artista (sin distinguir mayusculas), por ejemplo, la que trae
     * Ticketmaster para un concierto de Superboletos. Regresa cuantos
     * conciertos cambio.
     */
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query(value = """
            UPDATE concierto c
            SET imagen_url = (
                SELECT o.imagen_url
                FROM concierto o
                WHERE LOWER(o.artista) = LOWER(c.artista)
                  AND o.imagen_url IS NOT NULL
                ORDER BY o.id
                LIMIT 1)
            WHERE c.imagen_url IS NULL
              AND c.artista IS NOT NULL
              AND EXISTS (
                SELECT 1
                FROM concierto o
                WHERE LOWER(o.artista) = LOWER(c.artista)
                  AND o.imagen_url IS NOT NULL)
            """, nativeQuery = true)
    int completarImagenesPorArtista();
}
