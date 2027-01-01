package com.memelomanos.finderconciertos;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.memelomanos.finderconciertos.model.ArtistaUsuario;
import com.memelomanos.finderconciertos.model.Concierto;
import com.memelomanos.finderconciertos.model.OpcionCompra;
import com.memelomanos.finderconciertos.model.OrigenArtista;
import com.memelomanos.finderconciertos.model.Usuario;
import com.memelomanos.finderconciertos.repository.ArtistaUsuarioRepository;
import com.memelomanos.finderconciertos.repository.ConciertoRepository;
import com.memelomanos.finderconciertos.repository.ConciertoSpecifications;
import com.memelomanos.finderconciertos.repository.UsuarioRepository;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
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
    private ArtistaUsuarioRepository artistaUsuarioRepository;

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

    @Test
    @DisplayName("Respeta la restriccion uk_usuario_artista_origen")
    void guardar_ArtistaUsuarioRepetido_Falla() {
        Usuario usuario = usuarioRepository.saveAndFlush(
                new Usuario("Luis", "luis.unico@example.com", "hash"));
        Instant ahora = Instant.now();
        artistaUsuarioRepository.saveAndFlush(new ArtistaUsuario(
                usuario.getId(), "zoe", "Zoé", 0, OrigenArtista.MANUAL, ahora));

        assertThatThrownBy(() -> artistaUsuarioRepository.saveAndFlush(new ArtistaUsuario(
                usuario.getId(), "zoe", "ZOE", 0, OrigenArtista.MANUAL, ahora)))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    @DisplayName("Borra los artistas del usuario en cascada al eliminar al usuario")
    void eliminarUsuario_BorraSusArtistasEnCascada() {
        Usuario usuario = usuarioRepository.saveAndFlush(
                new Usuario("Luis", "luis.cascada@example.com", "hash"));
        artistaUsuarioRepository.saveAndFlush(new ArtistaUsuario(
                usuario.getId(), "zoe", "Zoé", 0, OrigenArtista.MANUAL, Instant.now()));

        usuarioRepository.delete(usuario);
        usuarioRepository.flush();
        assertThat(artistaUsuarioRepository.findByUsuarioId(usuario.getId())).isEmpty();
    }

    @Test
    void persisteElCartelYEncuentraFestivalesSinDuplicadosAlPaginar() {
        var fecha = LocalDate.of(2027, 5, 15);
        var festival = new Concierto("Sonidos del Valle", fecha, "CDMX", "Foro");
        festival.setTipo(Concierto.Tipo.FESTIVAL);
        festival.getArtistas().addAll(List.of("Luna Roja", "Luna Azul"));
        conciertoRepository.saveAndFlush(festival);
        var otro = new Concierto("Sonidos de la Sierra", fecha.plusDays(1), "CDMX", "Foro");
        otro.setTipo(Concierto.Tipo.FESTIVAL);
        otro.getArtistas().add("Luna Nueva");
        conciertoRepository.saveAndFlush(otro);
        conciertoRepository.saveAndFlush(new Concierto("Luna Llena", fecha, "CDMX", "Foro"));

        assertThat(jdbcTemplate.queryForList(
                "SELECT artista FROM concierto_artista WHERE concierto_id = ? ORDER BY posicion",
                String.class, festival.getId())).containsExactly("Luna Roja", "Luna Azul");

        var filtro = ConciertoSpecifications.porTipo(Concierto.Tipo.FESTIVAL)
                .and(ConciertoSpecifications.porArtista("Luna"));
        var pagina = conciertoRepository.findAll(filtro, PageRequest.of(0, 1, Sort.by("fecha")));
        assertThat(pagina.getTotalElements()).isEqualTo(2);
        assertThat(pagina.getTotalPages()).isEqualTo(2);
        assertThat(pagina.getContent()).extracting(Concierto::getId).containsExactly(festival.getId());
        assertThat(conciertoRepository.findAll(filtro, pagina.nextPageable()).getContent())
                .extracting(Concierto::getId).containsExactly(otro.getId());
    }

    private static Concierto importado() {
        Concierto concierto = new Concierto("Bad Bunny", LocalDate.of(2027, 3, 5), "Guadalajara", "Estadio Akron");
        concierto.setFuente("ticketmaster");
        concierto.setIdExterno("evento-esquema-1");
        return concierto;
    }
}
