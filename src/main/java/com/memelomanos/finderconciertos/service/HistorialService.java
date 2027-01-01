
package com.memelomanos.finderconciertos.service;

import com.memelomanos.finderconciertos.integracion.historial.LectorHistorial;
import com.memelomanos.finderconciertos.integracion.historial.LectorHistorialCsv;
import com.memelomanos.finderconciertos.integracion.historial.LectorHistorialYouTube;
import com.memelomanos.finderconciertos.integracion.historial.spotify.LectorHistorialSpotify;
import com.memelomanos.finderconciertos.model.ArtistaUsuario;
import com.memelomanos.finderconciertos.model.OrigenArtista;
import com.memelomanos.finderconciertos.repository.ArtistaUsuarioRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Service
public class HistorialService {

    private static final int LIMITE_ARTISTAS = 50;

    private final ArtistaUsuarioRepository artistaUsuarioRepository;
    private final LectorHistorialSpotify spotify;
    private final LectorHistorialYouTube youtube;
    private final LectorHistorialCsv csv;

    public HistorialService(ArtistaUsuarioRepository artistaUsuarioRepository,
            LectorHistorialSpotify spotify, LectorHistorialYouTube youtube, LectorHistorialCsv csv) {
        this.artistaUsuarioRepository = artistaUsuarioRepository;
        this.spotify = spotify;
        this.youtube = youtube;
        this.csv = csv;
    }

    @Transactional
    public ResultadoImportacion importarSpotify(Long usuarioId, List<MultipartFile> archivos) {
        return importar(usuarioId, archivos, OrigenArtista.SPOTIFY, spotify);
    }

    @Transactional
    public ResultadoImportacion importarYouTube(Long usuarioId, List<MultipartFile> archivos) {
        return importar(usuarioId, archivos, OrigenArtista.YOUTUBE, youtube);
    }

    @Transactional
    public ResultadoImportacion importarCsv(Long usuarioId, List<MultipartFile> archivos) {
        return importar(usuarioId, archivos, OrigenArtista.CSV, csv);
    }

    private ResultadoImportacion importar(Long usuarioId, List<MultipartFile> archivos,
            OrigenArtista origen, LectorHistorial lector) {

        if (archivos == null || archivos.isEmpty()) {
            throw new IllegalArgumentException(
                    "Debes proporcionar al menos un archivo de historial.");
        }

        Map<String, DatosArtista> artistas = new HashMap<>();
        int reproduccionesLeidas = 0;

        for (MultipartFile archivo : archivos) {
            if (archivo == null || archivo.isEmpty()) {
                throw new IllegalArgumentException(
                        "Uno de los archivos está vacío.");
            }

            try {
                byte[] contenido = archivo.getBytes();

                if (!lector.soporta(archivo.getOriginalFilename(), contenido)) {
                    String formato = switch (origen) {
                        case CSV -> "un CSV UTF-8 con encabezado artista,reproducciones";
                        case YOUTUBE -> "un JSON del historial de YouTube Music exportado con Google Takeout";
                        default -> "un JSON del historial de Spotify";
                    };
                    throw new IllegalArgumentException(
                            "El archivo no tiene un formato de historial compatible. Sube " + formato + ".");
                }

                Map<String, Integer> reproducciones = lector.leer(contenido);

                for (Map.Entry<String, Integer> entrada : reproducciones.entrySet()) {
                    String nombre = entrada.getKey();
                    int cantidad = entrada.getValue();

                    if (nombre == null || nombre.isBlank() || cantidad <= 0) {
                        continue;
                    }

                    String nombreNormalizado =
                            AgregadorConciertosService.normalizarTexto(nombre);

                    if (nombreNormalizado.isBlank()) {
                        continue;
                    }

                    DatosArtista datos = artistas.computeIfAbsent(
                            nombreNormalizado,
                            clave -> new DatosArtista(nombre.trim()));

                    datos.reproducciones = Math.addExact(datos.reproducciones, cantidad);
                    reproduccionesLeidas = Math.addExact(reproduccionesLeidas, cantidad);
                }

            } catch (IOException e) {
                throw new IllegalArgumentException(
                        "No se pudo leer el archivo de historial: "
                                + archivo.getOriginalFilename(), e);
            } catch (ArithmeticException e) {
                throw new IllegalArgumentException("El total de reproducciones excede el límite permitido.", e);
            }
        }

        List<Map.Entry<String, DatosArtista>> artistasOrdenados =
                new ArrayList<>(artistas.entrySet());

        artistasOrdenados.sort(
                Comparator.<Map.Entry<String, DatosArtista>>
                        comparingInt(entrada -> entrada.getValue().reproducciones)
                        .reversed()
                        .thenComparing(Map.Entry::getKey));

        List<ArtistaUsuario> artistasParaGuardar = new ArrayList<>();

        for (Map.Entry<String, DatosArtista> entrada
                : artistasOrdenados.stream().limit(LIMITE_ARTISTAS).toList()) {

            DatosArtista datos = entrada.getValue();

            artistasParaGuardar.add(new ArtistaUsuario(
                    usuarioId,
                    entrada.getKey(),
                    datos.nombreMostrado,
                    datos.reproducciones,
                    origen,
                    Instant.now()));
        }

        artistaUsuarioRepository.deleteByUsuarioIdAndOrigen(usuarioId, origen);
        artistaUsuarioRepository.flush();
        artistaUsuarioRepository.saveAll(artistasParaGuardar);

        return new ResultadoImportacion(
                reproduccionesLeidas,
                artistasParaGuardar.size());
    }

    private static class DatosArtista {

        private final String nombreMostrado;
        private int reproducciones;

        private DatosArtista(String nombreMostrado) {
            this.nombreMostrado = nombreMostrado;
        }
    }

    public record ResultadoImportacion(
            int reproduccionesLeidas,
            int artistasGuardados) {
    }
}
