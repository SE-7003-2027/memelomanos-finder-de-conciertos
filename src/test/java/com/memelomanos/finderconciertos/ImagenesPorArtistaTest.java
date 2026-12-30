package com.memelomanos.finderconciertos;

import static org.assertj.core.api.Assertions.assertThat;

import com.memelomanos.finderconciertos.model.Concierto;
import com.memelomanos.finderconciertos.repository.ConciertoRepository;
import java.time.LocalDate;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

/**
 * Prueba contra PostgreSQL la consulta que completa las imagenes de los
 * conciertos sin imagen con la de otro concierto del mismo artista.
 *
 * <p>Solo corre si DB_URL esta definida, como EsquemaBaseDeDatosTest.
 */
@SpringBootTest
@ActiveProfiles("test")
@EnabledIfEnvironmentVariable(named = "DB_URL", matches = ".+")
@Transactional
@DisplayName("Imágenes de conciertos por artista")
class ImagenesPorArtistaTest {

    @Autowired
    private ConciertoRepository conciertoRepository;

    @Test
    @DisplayName("Los conciertos sin imagen toman la de otro concierto del mismo artista")
    void completarImagenesPorArtista() {
        Concierto conImagen = new Concierto("Zoé", LocalDate.of(2027, 4, 1), "CDMX", "Palacio de los Deportes");
        conImagen.setImagenUrl("https://example.com/zoe.jpg");
        conciertoRepository.saveAndFlush(conImagen);
        Long sinImagen = conciertoRepository.saveAndFlush(
                new Concierto("zoé", LocalDate.of(2027, 4, 8), "Puebla", "Auditorio GNP")).getId();
        Long otroArtista = conciertoRepository.saveAndFlush(
                new Concierto("Caifanes", LocalDate.of(2027, 4, 15), "Monterrey", "Arena Monterrey")).getId();

        assertThat(conciertoRepository.completarImagenesPorArtista()).isEqualTo(1);

        assertThat(conciertoRepository.findById(sinImagen).orElseThrow().getImagenUrl())
                .isEqualTo("https://example.com/zoe.jpg");
        assertThat(conciertoRepository.findById(otroArtista).orElseThrow().getImagenUrl()).isNull();
    }

    @Test
    @DisplayName("No cambia los conciertos que ya tienen imagen")
    void noCambiaImagenesExistentes() {
        Concierto primero = new Concierto("Molotov", LocalDate.of(2027, 5, 1), "CDMX", "Foro Sol");
        primero.setImagenUrl("https://example.com/molotov-1.jpg");
        conciertoRepository.saveAndFlush(primero);
        Concierto segundo = new Concierto("Molotov", LocalDate.of(2027, 5, 9), "Tijuana", "Estadio Caliente");
        segundo.setImagenUrl("https://example.com/molotov-2.jpg");
        Long idSegundo = conciertoRepository.saveAndFlush(segundo).getId();

        assertThat(conciertoRepository.completarImagenesPorArtista()).isZero();
        assertThat(conciertoRepository.findById(idSegundo).orElseThrow().getImagenUrl())
                .isEqualTo("https://example.com/molotov-2.jpg");
    }
}
