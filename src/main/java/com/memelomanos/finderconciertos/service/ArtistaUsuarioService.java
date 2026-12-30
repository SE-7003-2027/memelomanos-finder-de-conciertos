package com.memelomanos.finderconciertos.service;

import com.memelomanos.finderconciertos.model.ArtistaUsuario;
import com.memelomanos.finderconciertos.model.ArtistaUsuarioResponse;
import com.memelomanos.finderconciertos.model.OrigenArtista;
import com.memelomanos.finderconciertos.repository.ArtistaUsuarioRepository;
import com.memelomanos.finderconciertos.model.ArtistaRecomendacion;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;


import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Administra los artistas que escucha cada usuario y calcula su ranking
 * combinando sus fuentes
 */
@Service
public class ArtistaUsuarioService implements HistorialArtistasService {

    public static final int LIMITE_MINIMO = 1;
    public static final int LIMITE_DEFECTO = 20;
    public static final int LIMITE_MAXIMO = 50;
    private static final double PESO_MANUAL = 1.0;

    private final ArtistaUsuarioRepository artistaUsuarioRepository;
    private final Clock reloj;

    @Autowired
    public ArtistaUsuarioService(ArtistaUsuarioRepository artistaUsuarioRepository) {
        this(artistaUsuarioRepository, Clock.systemUTC());
    }

    ArtistaUsuarioService(ArtistaUsuarioRepository artistaUsuarioRepository, Clock reloj) {
        this.artistaUsuarioRepository = artistaUsuarioRepository;
        this.reloj = reloj;
    }

    @Transactional
    public ArtistaUsuarioResponse agregarManual(Long usuarioId, String nombre) {
        String normalizado = validarYNormalizarNombre(nombre);
        String mostrado = nombre.strip();
        Instant ahora = reloj.instant();

        ArtistaUsuario registro = artistaUsuarioRepository
                .findByUsuarioIdAndArtistaAndOrigen(usuarioId, normalizado, OrigenArtista.MANUAL)
                .orElseGet(() -> new ArtistaUsuario(
                        usuarioId, normalizado, mostrado, 0, OrigenArtista.MANUAL, ahora));

        registro.setNombreMostrado(mostrado);
        registro.setActualizadoEn(ahora);
        artistaUsuarioRepository.save(registro);

        return listarArtistas(usuarioId).stream()
                .filter(item -> AgregadorConciertosService.normalizarTexto(item.nombre()).equals(normalizado))
                .findFirst()
                .orElseGet(() -> new ArtistaUsuarioResponse(
                        mostrado, List.of(OrigenArtista.MANUAL), 0, PESO_MANUAL));
    }

    @Transactional(readOnly = true)
    public List<ArtistaUsuarioResponse> listarArtistas(Long usuarioId) {
        List<ArtistaUsuario> registros = artistaUsuarioRepository.findByUsuarioId(usuarioId);
        if (registros.isEmpty()) {
            return List.of();
        }

        Map<OrigenArtista, Integer> maxPorOrigen = calcularMaximosPorOrigen(registros);
        Map<String, List<ArtistaUsuario>> porArtista = new LinkedHashMap<>();
        for (ArtistaUsuario registro : registros) {
            porArtista.computeIfAbsent(registro.getArtista(), k -> new ArrayList<>())
                    .add(registro);
        }

        return porArtista.values().stream()
                .map(grupo -> consolidarArtista(grupo, maxPorOrigen))
                .sorted(Comparator
                        .comparingDouble(ArtistaUsuarioResponse::peso).reversed()
                        .thenComparing(item -> !item.fuentes().contains(OrigenArtista.MANUAL))
                        .thenComparing(Comparator.comparingInt(ArtistaUsuarioResponse::reproducciones).reversed())
                        .thenComparing(ArtistaUsuarioResponse::nombre, String.CASE_INSENSITIVE_ORDER))
                .toList();
    }

    @Transactional(readOnly = true)
    public List<ArtistaUsuarioResponse> obtenerArtistasTop(Long usuarioId, int limite) {
        if (limite < LIMITE_MINIMO || limite > LIMITE_MAXIMO) {
            throw new IllegalArgumentException(
                    "El límite debe estar entre " + LIMITE_MINIMO + " y " + LIMITE_MAXIMO);
        }
        return listarArtistas(usuarioId).stream()
                .limit(limite)
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public List<ArtistaRecomendacion> obtenerArtistasEscuchados(Long usuarioId) {
    return listarArtistas(usuarioId).stream()
            .limit(LIMITE_DEFECTO)
            .map(a -> new ArtistaRecomendacion(
                    a.nombre(),
                    a.peso(),
                    a.nombre(),
                    false))
            .toList();
    }

    @Transactional
    public void eliminarArtista(Long usuarioId, String nombre) {
        String normalizado = validarYNormalizarNombre(nombre);
        artistaUsuarioRepository.deleteByUsuarioIdAndArtista(usuarioId, normalizado);
    }

    private static String validarYNormalizarNombre(String nombre) {
        String normalizado = AgregadorConciertosService.normalizarTexto(nombre);
        if (normalizado.isEmpty()) {
            throw new IllegalArgumentException("El nombre del artista no puede estar vacío");
        }
        return normalizado;
    }

    private static Map<OrigenArtista, Integer> calcularMaximosPorOrigen(List<ArtistaUsuario> registros) {
        Map<OrigenArtista, Integer> maximos = new EnumMap<>(OrigenArtista.class);
        for (ArtistaUsuario registro : registros) {
            if (registro.getOrigen() != OrigenArtista.MANUAL) {
                maximos.merge(registro.getOrigen(), registro.getReproducciones(), Math::max);
            }
        }
        return maximos;
    }

    private static ArtistaUsuarioResponse consolidarArtista(
            List<ArtistaUsuario> grupo,
            Map<OrigenArtista, Integer> maxPorOrigen) {
        double pesoMaximo = 0.0;
        int reproduccionesImportadas = 0;
        ArtistaUsuario preferido = null;

        for (ArtistaUsuario registro : grupo) {
            double peso = calcularPeso(registro, maxPorOrigen);
            if (peso > pesoMaximo) {
                pesoMaximo = peso;
            }
            if (registro.getOrigen() != OrigenArtista.MANUAL) {
                reproduccionesImportadas += registro.getReproducciones();
            }
            if (esMejorNombre(registro, preferido)) {
                preferido = registro;
            }
        }

        List<OrigenArtista> fuentes = grupo.stream()
                .map(ArtistaUsuario::getOrigen)
                .distinct()
                .sorted()
                .toList();

        return new ArtistaUsuarioResponse(
                preferido.getNombreMostrado(),
                fuentes,
                reproduccionesImportadas,
                pesoMaximo);
    }

    private static double calcularPeso(
            ArtistaUsuario registro,
            Map<OrigenArtista, Integer> maxPorOrigen) {
        if (registro.getOrigen() == OrigenArtista.MANUAL) {
            return PESO_MANUAL;
        }
        int maximo = maxPorOrigen.getOrDefault(registro.getOrigen(), 0);
        return maximo > 0 ? (double) registro.getReproducciones() / maximo : 0.0;
    }

    private static boolean esMejorNombre(ArtistaUsuario candidato, ArtistaUsuario actual) {
        if (actual == null) {
            return true;
        }
        if (candidato.getOrigen() == OrigenArtista.MANUAL && actual.getOrigen() != OrigenArtista.MANUAL) {
            return true;
        }
        if (actual.getOrigen() == OrigenArtista.MANUAL && candidato.getOrigen() != OrigenArtista.MANUAL) {
            return false;
        }
        return candidato.getReproducciones() > actual.getReproducciones();
    }
}
