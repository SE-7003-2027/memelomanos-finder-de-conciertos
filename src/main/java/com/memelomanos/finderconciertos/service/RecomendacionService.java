package com.memelomanos.finderconciertos.service;

import com.memelomanos.finderconciertos.model.ArtistaRecomendacion;
import com.memelomanos.finderconciertos.model.Concierto;
import com.memelomanos.finderconciertos.model.ConciertoRecomendado;
import com.memelomanos.finderconciertos.model.PaginaRecomendacionesResponse;
import com.memelomanos.finderconciertos.repository.ConciertoRepository;
import com.memelomanos.finderconciertos.repository.ConciertoSpecifications;
import com.memelomanos.finderconciertos.integracion.lastfm.ArtistaSimilar;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.beans.factory.annotation.Autowired;

@Service
public class RecomendacionService {

    private static final Logger log = LoggerFactory.getLogger(RecomendacionService.class);

    private static final int MAX_ARTISTAS_DIRECTOS = 20;
    private static final ZoneId ZONA_CDMX =
            ZoneId.of("America/Mexico_City");

    private final ConciertoRepository conciertoRepository;
    private final ArtistaService artistaService;
    private final Clock reloj;

        @Autowired
        public RecomendacionService(
        ConciertoRepository conciertoRepository,
        ArtistaService artistaService) {
        this(conciertoRepository, artistaService, Clock.system(ZONA_CDMX));
        }

        RecomendacionService(
        ConciertoRepository conciertoRepository,
        Clock reloj) {
        this(conciertoRepository, null, reloj);
        }

        RecomendacionService(
        ConciertoRepository conciertoRepository,
        ArtistaService artistaService,
        Clock reloj) {
        this.conciertoRepository = conciertoRepository;
        this.artistaService = artistaService;
         this.reloj = reloj;
        }

        public PaginaRecomendacionesResponse recomendarParaUsuario(
        List<ArtistaRecomendacion> artistas,
        String ciudad,
        LocalDate fechaDesde,
        LocalDate fechaHasta,
        Set<Long> favoritos,
        int pagina,
        int tamano) {

         boolean sinHistorial = artistas == null || artistas.isEmpty();

        List<ArtistaRecomendacion> artistasConSimilares =
        agregarArtistasSimilares(artistas);

        List<ConciertoRecomendado> recomendaciones = recomendar(
        artistasConSimilares,
        ciudad,
        fechaDesde,
        fechaHasta,
        favoritos);

    return paginar(
            recomendaciones,
            pagina,
            tamano,
            sinHistorial);
        }

    @Transactional(readOnly = true)
    public List<ConciertoRecomendado> recomendar(
            List<ArtistaRecomendacion> artistas,
            String ciudad,
            LocalDate fechaDesde,
            LocalDate fechaHasta,
            Set<Long> favoritos) {

        LocalDate hoy = LocalDate.now(reloj);

        if (fechaDesde != null && fechaHasta != null
                && fechaDesde.isAfter(fechaHasta)) {
            throw new IllegalArgumentException(
                    "La fechaDesde no puede ser posterior a fechaHasta");
        }

        LocalDate inicio = fechaDesde == null || fechaDesde.isBefore(hoy)
                ? hoy
                : fechaDesde;

        if (fechaHasta != null && inicio.isAfter(fechaHasta)) {
            return List.of();
        }

        Map<String, ArtistaRecomendacion> artistasValidos =
                construirMapaArtistas(artistas);

        if (artistasValidos.isEmpty()) {
            return List.of();
        }

        Specification<Concierto> filtros =
                ConciertoSpecifications.desdeFecha(inicio)
                        .and((concierto, consulta, constructor) ->
                                constructor.isTrue(
                                        concierto.get("disponible")));

        if (ciudad != null && !ciudad.isBlank()) {
            filtros = filtros.and(
                    ConciertoSpecifications.porCiudad(ciudad));
        }

        if (fechaHasta != null) {
            filtros = filtros.and(
                    ConciertoSpecifications.hastaFecha(fechaHasta));
        }

        List<Concierto> conciertos = conciertoRepository.findAll(
                filtros,
                Sort.by(
                        Sort.Order.asc("fecha"),
                        Sort.Order.asc("id")));

        Set<Long> idsFavoritos =
                favoritos == null ? Set.of() : favoritos;

        return conciertos.stream()
                .filter(concierto -> concierto != null)
                .filter(concierto -> concierto.getId() != null)
                .filter(Concierto::isDisponible)
                .filter(concierto -> concierto.getFecha() != null)
                .filter(concierto -> !concierto.getFecha().isBefore(hoy))
                .filter(concierto ->
                        !idsFavoritos.contains(concierto.getId()))
                .map(concierto -> crearRecomendacion(
                        concierto, artistasValidos, hoy))
                .filter(recomendacion -> recomendacion != null)
                .sorted(Comparator
                        .comparingDouble(
                                ConciertoRecomendado::puntuacion)
                        .reversed()
                        .thenComparing(
                                recomendacion ->
                                        recomendacion.concierto().getFecha())
                        .thenComparing(
                                recomendacion ->
                                        recomendacion.concierto().getId()))
                .toList();
    }


    public PaginaRecomendacionesResponse paginar(
            List<ConciertoRecomendado> recomendaciones,
            int pagina,
            int tamano,
            boolean sinHistorial) {

        if (pagina < 0) {
            throw new IllegalArgumentException(
                    "La pagina no puede ser negativa");
        }

        if (tamano < 1 || tamano > 100) {
            throw new IllegalArgumentException(
                    "El tamano debe estar entre 1 y 100");
        }

        List<ConciertoRecomendado> resultados =
                recomendaciones == null ? List.of() : recomendaciones;

        long inicioLong = (long) pagina * tamano;
        int inicio = (int) Math.min(inicioLong, resultados.size());
        int fin = Math.min(inicio + tamano, resultados.size());

        List<ConciertoRecomendado> contenido =
                new ArrayList<>(resultados.subList(inicio, fin));

        int totalElementos = resultados.size();
        int totalPaginas = (int) Math.ceil(
                (double) totalElementos / tamano);

        return new PaginaRecomendacionesResponse(
                contenido,
                pagina,
                tamano,
                totalElementos,
                totalPaginas,
                sinHistorial);
    }

    private Map<String, ArtistaRecomendacion> construirMapaArtistas(
        List<ArtistaRecomendacion> artistas) {

    Map<String, ArtistaRecomendacion> resultado = new HashMap<>();

    if (artistas == null) {
        return resultado;
    }

    List<ArtistaRecomendacion> directos = artistas.stream()
            .filter(artista -> artista != null)
            .filter(artista -> !artista.similar())
            .filter(artista -> Double.isFinite(artista.peso()))
            .filter(artista -> artista.peso() > 0)
            .sorted(Comparator.comparingDouble(
                    ArtistaRecomendacion::peso).reversed())
            .limit(MAX_ARTISTAS_DIRECTOS)
            .toList();

    for (ArtistaRecomendacion artista : directos) {
        String clave = normalizar(artista.nombre());

        if (clave.isBlank()) {
            continue;
        }

        resultado.merge(
                clave,
                artista,
                (actual, nuevo) ->
                        actual.peso() >= nuevo.peso()
                                ? actual : nuevo);
    }

    for (ArtistaRecomendacion artista : artistas) {
        if (artista == null
                || !artista.similar()
                || !Double.isFinite(artista.peso())
                || artista.peso() <= 0) {
            continue;
        }

        String clave = normalizar(artista.nombre());

        if (clave.isBlank()) {
            continue;
        }

        ArtistaRecomendacion existente = resultado.get(clave);

        if (existente != null && !existente.similar()) {
            continue;
        }

        resultado.merge(
                clave,
                artista,
                (actual, nuevo) ->
                        actual.peso() >= nuevo.peso()
                                ? actual : nuevo);
         }

    return resultado;
        }

    private ConciertoRecomendado crearRecomendacion(
            Concierto concierto,
            Map<String, ArtistaRecomendacion> artistas,
            LocalDate hoy) {

        ArtistaRecomendacion artista =
                artistas.get(normalizar(concierto.getArtista()));

        if (artista == null) {
            return null;
        }

        double factorFecha = calcularFactorFecha(
                hoy, concierto.getFecha());

        double puntuacion = artista.peso() * factorFecha;

        String motivo = artista.similar()
                ? "Parecido a " + artista.artistaOrigen()
                        + ", que escuchas"
                : "Escuchas a " + artista.nombre();

        return new ConciertoRecomendado(
                concierto,
                puntuacion,
                motivo,
                artista.similar());
    }

    double calcularFactorFecha(LocalDate hoy, LocalDate fechaConcierto) {
        long dias = ChronoUnit.DAYS.between(hoy, fechaConcierto);

        if (dias <= 30) {
            return 1.0;
        }

        if (dias >= 365) {
            return 0.5;
        }

        return 1.0 - 0.5 * (dias - 30) / 335.0;
    }

    private List<ArtistaRecomendacion> agregarArtistasSimilares(
        List<ArtistaRecomendacion> artistas) {

    List<ArtistaRecomendacion> resultado =
            new ArrayList<>();

    if (artistas == null || artistas.isEmpty()) {
        return resultado;
    }

    resultado.addAll(artistas);

    if (artistaService == null) {
        return resultado;
    }

    List<ArtistaRecomendacion> directos = artistas.stream()
            .filter(artista -> artista != null)
            .filter(artista -> !artista.similar())
            .filter(artista -> Double.isFinite(artista.peso()))
            .filter(artista -> artista.peso() > 0)
            .sorted(Comparator.comparingDouble(
                    ArtistaRecomendacion::peso).reversed())
            .limit(MAX_ARTISTAS_DIRECTOS)
            .toList();

    for (ArtistaRecomendacion directo : directos) {
        try {
            List<ArtistaSimilar> similares =
                    artistaService.obtenerSimilares(
                            directo.nombre(),
                            ArtistaService.MAXIMO_SIMILARES);

            for (ArtistaSimilar similar : similares) {
                if (similar == null
                        || similar.nombre() == null
                        || similar.nombre().isBlank()
                        || !Double.isFinite(similar.similitud())
                        || similar.similitud() < 0.3
                        || similar.similitud() > 1.0) {
                    continue;
                }

                double pesoSimilar =
                        0.6 * directo.peso() * similar.similitud();

                resultado.add(new ArtistaRecomendacion(
                        similar.nombre(),
                        pesoSimilar,
                        directo.nombre(),
                        true));
            }
        } catch (RuntimeException ex) {
         log.warn(
            "No fue posible obtener artistas similares para '{}': {}",
            directo.nombre(),
            ex.getMessage());
        }
    }

    return resultado;
        }

    private String normalizar(String nombre) {
        return nombre == null
                ? ""
                : nombre.strip().toLowerCase(Locale.ROOT);
    }
}
