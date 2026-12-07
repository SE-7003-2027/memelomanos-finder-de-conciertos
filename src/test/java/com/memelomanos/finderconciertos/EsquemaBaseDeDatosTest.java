package com.memelomanos.finderconciertos;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.memelomanos.finderconciertos.model.Concierto;
import com.memelomanos.finderconciertos.model.OpcionCompra;
import com.memelomanos.finderconciertos.model.Usuario;
import com.memelomanos.finderconciertos.repository.ConciertoRepository;
import com.memelomanos.finderconciertos.repository.UsuarioRepository;
import java.math.BigDecimal;
import java.time.LocalDate;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

/**
 * Arranca la aplicacion completa contra PostgreSQL (ADR-008). Si arranca,
 * Flyway aplico todas las migraciones y Hibernate (ddl-auto: validate)
 * confirmo que las entidades coinciden con la base.
 *
 * <p>Necesita una base real, asi que solo corre si DB_URL esta definida:
 * el CI la define con su servicio de PostgreSQL. En tu computadora,
 * levanta la base y ejecuta
 * {@code DB_URL=jdbc:postgresql://localhost:5432/finder_conciertos ./mvnw test}.
 */
@SpringBootTest
@ActiveProfiles("test")
@EnabledIfEnvironmentVariable(named = "DB_URL", matches = ".+")
@Transactional
@DisplayName("Esquema de la base de datos (Flyway)")
class EsquemaBaseDeDatosTest {

    @Autowired
    private Flyway flyway;

    @Autowired
    private ConciertoRepository conciertoRepository;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private UsuarioRepository usuarioRepository;

    @Test
    @DisplayName("Aplica todas las migraciones al arrancar")
    void arranque_AplicaLasMigraciones() {
        assertThat(flyway.info().current()).isNotNull();
        assertThat(flyway.info().pending()).isEmpty();
    }

    @Test
    @DisplayName("Guarda un concierto y lo marca como favorito de un usuario")
    void guardar_ConciertoYFavorito() {
        Concierto concierto = conciertoRepository.saveAndFlush(
                new Concierto("Queen", LocalDate.of(2027, 2, 20), "CDMX", "Auditorio Nacional"));
        Usuario usuario = new Usuario("Prueba", "esquema@ejemplo.com", "hash");
        usuario.agregarFavorito(concierto);
        usuarioRepository.saveAndFlush(usuario);

        Usuario leido = usuarioRepository.findById(usuario.getId()).orElseThrow();
        assertThat(leido.getFavoritos()).containsExactly(concierto);
    }

    @Test
    @DisplayName("Respeta la restriccion uk_concierto_fuente_id_externo")
    void guardar_EventoImportadoRepetido_Falla() {
        conciertoRepository.saveAndFlush(importado());

        assertThatThrownBy(() -> conciertoRepository.saveAndFlush(importado()))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    @DisplayName("Guarda un concierto con sus opciones de compra y disponible por defecto")
    void guardar_ConciertoConOpcionesDeCompra() {
        Concierto concierto = importado();
        concierto.agregarOpcionCompra(new OpcionCompra(
                "ticketmaster", "https://www.ticketmaster.com.mx/evento", new BigDecimal("850.00"), false));
        concierto.agregarOpcionCompra(new OpcionCompra(
                "viagogo", "https://www.viagogo.com/evento", new BigDecimal("1200.50"), true));
        conciertoRepository.saveAndFlush(concierto);

        Concierto leido = conciertoRepository.findById(concierto.getId()).orElseThrow();
        assertThat(leido.isDisponible()).isTrue();
        assertThat(leido.getOpcionesCompra()).hasSize(2);
    }

    @Test
    @DisplayName("Un usuario nuevo queda con el rol USUARIO por defecto")
    void guardar_UsuarioConRolPorDefecto() {
        Usuario usuario = usuarioRepository.saveAndFlush(
                new Usuario("Ana", "ana.rol@example.com", "hash"));

        String rol = jdbcTemplate.queryForObject(
                "SELECT rol FROM usuario WHERE id = ?", String.class, usuario.getId());
        assertThat(rol).isEqualTo("USUARIO");
    }

    private static Concierto importado() {
        Concierto concierto = new Concierto("Bad Bunny", LocalDate.of(2027, 3, 5), "Guadalajara", "Estadio Akron");
        concierto.setFuente("ticketmaster");
        concierto.setIdExterno("evento-esquema-1");
        return concierto;
    }
}
