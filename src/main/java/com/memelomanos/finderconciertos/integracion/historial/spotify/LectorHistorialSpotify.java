package com.memelomanos.finderconciertos.integracion.historial.spotify;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.memelomanos.finderconciertos.integracion.historial.LectorHistorial;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.util.HashMap;
import java.util.Map;

@Component
public class LectorHistorialSpotify implements LectorHistorial {

    private static final int DURACION_MINIMA_MS = 30_000;

    private final ObjectMapper objectMapper;

    public LectorHistorialSpotify(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
    }

    @Override
    public boolean soporta(String nombreArchivo, byte[] contenido) {
        try {
            JsonNode raiz = objectMapper.readTree(contenido);

            if (raiz == null || !raiz.isArray()) {
                return false;
            }

            if (raiz.isEmpty()) {
                return nombreArchivo != null
                        && (nombreArchivo.startsWith("StreamingHistory_music_")
                        || nombreArchivo.startsWith("Streaming_History_Audio_"));
            }

            for (JsonNode registro : raiz) {
                if (registro.has("artistName") && registro.has("msPlayed")
                        || registro.has("master_metadata_album_artist_name")
                        && registro.has("ms_played")) {
                    return true;
                }
            }

            return false;

        } catch (IOException e) {
            return false;
        }
    }

    @Override
    public Map<String, Integer> leer(byte[] contenido) throws IOException {
        JsonNode raiz = objectMapper.readTree(contenido);

        if (raiz == null || !raiz.isArray()) {
            throw new IOException(
                    "El historial de Spotify no tiene un formato JSON válido.");
        }

        Map<String, Integer> reproducciones = new HashMap<>();

        for (JsonNode registro : raiz) {
            if (!registro.isObject()) {
                throw new IOException(
                        "El historial de Spotify contiene un registro inválido.");
            }

            boolean formatoAntiguo =
                    registro.has("artistName") || registro.has("msPlayed");

            String campoArtista = formatoAntiguo
                    ? "artistName"
                    : "master_metadata_album_artist_name";

            String campoDuracion = formatoAntiguo
                    ? "msPlayed"
                    : "ms_played";

            if (!registro.has(campoArtista) || !registro.has(campoDuracion)) {
                throw new IOException(
                        "El historial de Spotify contiene campos incompletos.");
            }

            JsonNode artistaNode = registro.get(campoArtista);
            JsonNode duracionNode = registro.get(campoDuracion);

            if (!artistaNode.isNull() && !artistaNode.isTextual()) {
                throw new IOException(
                        "El nombre del artista tiene un formato inválido.");
            }

            if (!duracionNode.isNumber()) {
                throw new IOException(
                        "La duración de una reproducción tiene un formato inválido.");
            }

            String artista = artistaNode.isNull()
                    ? null
                    : artistaNode.asText();

            long duracion = duracionNode.asLong();

            if (artista == null || artista.isBlank()
                    || duracion < DURACION_MINIMA_MS) {
                continue;
            }

            artista = artista.trim();
            reproducciones.merge(artista, 1, Integer::sum);
        }

        return reproducciones;
    }
}
