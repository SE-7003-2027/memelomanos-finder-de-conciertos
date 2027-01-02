package com.memelomanos.finderconciertos.integracion.ticketmaster;

import com.memelomanos.finderconciertos.integracion.ConciertoExterno;
import com.memelomanos.finderconciertos.integracion.CriteriosBusqueda;
import com.memelomanos.finderconciertos.integracion.ProveedorConciertos;
import com.memelomanos.finderconciertos.integracion.ticketmaster.dto.RespuestaTicketmaster.Evento;
import com.memelomanos.finderconciertos.integracion.ticketmaster.dto.RespuestaTicketmaster.Fechas;
import com.memelomanos.finderconciertos.integracion.ticketmaster.dto.RespuestaTicketmaster.Inicio;
import com.memelomanos.finderconciertos.integracion.ticketmaster.dto.RespuestaTicketmaster.Nombre;
import com.memelomanos.finderconciertos.model.Concierto;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

import java.time.Duration;
import java.time.LocalDate;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

@Component
public class TicketmasterProveedor implements ProveedorConciertos {

    public static final String FUENTE = "TICKETMASTER";
    private static final Duration TIEMPO_CONEXION = Duration.ofSeconds(3);
    private static final Duration TIEMPO_LECTURA = Duration.ofSeconds(5);

    private static final Pattern FESTIVAL = Pattern.compile("\\b(festival|festivals|festivales)\\b",
            Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE);

    private final TicketmasterCliente cliente;

    @Autowired
    public TicketmasterProveedor(
            RestClient.Builder builder,
            @Value("${proveedores.ticketmaster.habilitado:true}") boolean habilitado,
            @Value("${proveedores.ticketmaster.api-key:}") String apiKey
    ) {
        this(habilitado && apiKey != null && !apiKey.isBlank()
                ? crearCliente(builder, apiKey.strip())
                : null);
    }

    TicketmasterProveedor(TicketmasterCliente cliente) {
        this.cliente = cliente;
    }

    @Override
    public List<ConciertoExterno> buscar(CriteriosBusqueda criterios) {
        CriteriosBusqueda filtros = criterios == null ? CriteriosBusqueda.vacio() : criterios;
        return buscar(
                filtros.artista(),
                filtros.ciudad(),
                filtros.fechaDesde(),
                filtros.fechaHasta()
        );
    }

    @Override
    public String nombre() {
        return FUENTE;
    }

    @Override
    public boolean estaHabilitado() {
        return cliente != null;
    }

    @Override
    public CatalogoProveedor descargarCatalogoCompleto() {
        Catalogo catalogo = descargarCatalogo();
        return new CatalogoProveedor(catalogo.eventos(), catalogo.cancelados(), catalogo.completo());
    }

    public List<ConciertoExterno> buscar(
            String artista, String ciudad, LocalDate fechaDesde, LocalDate fechaHasta
    ) {
        if (cliente == null) {
            return List.of();
        }

        return cliente.buscarEventos(artista, ciudad, fechaDesde, fechaHasta).stream()
                .filter(Objects::nonNull)
                .map(this::convertir)
                .toList();
    }

    public record Catalogo(List<ConciertoExterno> eventos, Set<String> cancelados, boolean completo) {}

    public Catalogo descargarCatalogo() {
        if (cliente == null) {
            return new Catalogo(List.of(), Set.of(), false);
        }

        var descarga = cliente.descargar(null, null, null, null);
        var eventos = descarga.eventos().stream().filter(Objects::nonNull).toList();
        var cancelados = eventos.stream()
                .filter(evento -> evento.dates() != null && evento.dates().status() != null)
                .filter(evento -> "canceled".equalsIgnoreCase(evento.dates().status().code()))
                .map(Evento::id)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());
        return new Catalogo(eventos.stream().map(this::convertir).toList(), cancelados, descarga.completa());
    }

    private static TicketmasterCliente crearCliente(RestClient.Builder builder, String apiKey) {
        var peticiones = new SimpleClientHttpRequestFactory();
        peticiones.setConnectTimeout(TIEMPO_CONEXION);
        peticiones.setReadTimeout(TIEMPO_LECTURA);
        return new TicketmasterCliente(builder.clone().requestFactory(peticiones), apiKey);
    }

    private ConciertoExterno convertir(Evento evento) {
        var fecha = Optional.ofNullable(evento.dates())
                .map(Fechas::start)
                .map(Inicio::localDate)
                .orElse(null);
        var recinto = evento.recintos() == null ? null : primero(evento.recintos().venues());
        var ciudad = recinto == null ? null : recinto.city();
        var ubicacion = recinto == null ? null : recinto.location();
        var precio = primero(evento.priceRanges());
        boolean festival = esFestival(evento);

        return new ConciertoExterno(
                FUENTE,
                evento.id(),
                evento.name(),
                fecha,
                ciudad == null ? null : ciudad.name(),
                recinto == null ? null : recinto.name(),
                evento.url(),
                evento.urlImagenPrincipal(),
                ubicacion == null ? null : ubicacion.latitude(),
                ubicacion == null ? null : ubicacion.longitude(),
                precio == null ? null : precio.min(),
                festival ? Concierto.Tipo.FESTIVAL : Concierto.Tipo.CONCIERTO,
                festival ? cartel(evento) : List.of()
        );
    }

    private static boolean esFestival(Evento evento) {
        if (evento.classifications() != null) {
            for (var categoria : evento.classifications()) {
                if (categoria != null && (esFestival(categoria.segment()) || esFestival(categoria.genre())
                        || esFestival(categoria.subGenre()) || esFestival(categoria.type())
                        || esFestival(categoria.subType()))) {
                    return true;
                }
            }
        }
        return evento.name() != null && FESTIVAL.matcher(evento.name()).find();
    }

    private static boolean esFestival(Nombre campo) {
        return campo != null && campo.name() != null && FESTIVAL.matcher(campo.name()).find();
    }

    private static List<String> cartel(Evento evento) {
        if (evento.recintos() == null || evento.recintos().attractions() == null) {
            return List.of();
        }
        var artistas = new LinkedHashSet<String>();
        for (var artista : evento.recintos().attractions()) {
            if (artista != null && artista.name() != null && !artista.name().isBlank()) {
                artistas.add(artista.name().strip());
            }
        }
        return List.copyOf(artistas);
    }

    private static <T> T primero(List<T> elementos) {
        return elementos == null || elementos.isEmpty() ? null : elementos.getFirst();
    }
}
