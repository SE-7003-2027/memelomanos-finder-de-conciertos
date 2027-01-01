package com.memelomanos.finderconciertos.integracion.historial;

import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.IOException;
import java.util.LinkedHashMap;
import java.util.Map;

import org.springframework.stereotype.Component;

@Component
public class LectorHistorialYouTube implements LectorHistorial {
    private static final ObjectMapper JSON = new ObjectMapper().enable(DeserializationFeature.FAIL_ON_TRAILING_TOKENS);
    private static final String SUFIJO = " - Topic";

    @Override
    public boolean soporta(String nombreArchivo, byte[] contenido) {
        try {
            JsonNode historial = JSON.readTree(contenido);
            if (historial == null || !historial.isArray()) {
                return false;
            }
            for (JsonNode entrada : historial) {
                String origen = entrada.path("header").textValue();
                if ("YouTube Music".equals(origen) || "YouTube".equals(origen)) {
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
        JsonNode historial = JSON.readTree(contenido);
        if (historial == null || !historial.isArray()) {
            throw new IOException("El historial de YouTube debe ser una lista de reproducciones");
        }

        Map<String, Integer> artistas = new LinkedHashMap<>();
        for (JsonNode entrada : historial) {
            if (!entrada.path("header").isTextual()) {
                throw new IOException("Falta el campo header en una entrada del historial de YouTube");
            }
            if (!"YouTube Music".equals(entrada.get("header").textValue())) {
                continue;
            }
            String nombre = entrada.path("subtitles").path(0).path("name").textValue();
            if (nombre == null) {
                continue;
            }
            nombre = nombre.strip();
            if (nombre.endsWith(SUFIJO)) {
                nombre = nombre.substring(0, nombre.length() - SUFIJO.length()).strip();
            }
            if (!nombre.isEmpty()) {
                artistas.merge(nombre, 1, Integer::sum);
            }
        }
        return artistas;
    }
}
