package com.memelomanos.finderconciertos.integracion.lastfm;

import com.fasterxml.jackson.databind.JsonNode;
import java.util.ArrayList;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

public class LastFmCliente {

    private static final Logger log = LoggerFactory.getLogger(LastFmCliente.class);
    private final RestClient cliente;
    private final String clave;

    LastFmCliente(RestClient cliente, String clave) {
        this.cliente = cliente;
        this.clave = clave == null ? "" : clave;
        if (this.clave.isBlank()) {
            log.warn("Sin LASTFM_API_KEY, no se consultaran artistas similares.");
        }
    }

    public List<ArtistaSimilar> buscarSimilares(String nombre, int limite) {
        if (clave.isBlank() || limite <= 0) {
            return List.of();
        }

        try {
            JsonNode respuesta = cliente.get()
                    .uri("?method=artist.getSimilar&artist={artista}&limit={limite}&api_key={clave}&format=json",
                            nombre, limite, clave)
                    .retrieve().body(JsonNode.class);
            if (respuesta != null && respuesta.path("similarartists").path("artist").isArray()) {
                return leerArtistas(respuesta.path("similarartists").path("artist"), limite);
            }
            log.warn("Last.fm devolvio una respuesta inesperada.");
        } catch (RestClientException e) {
            // El mensaje de la excepcion puede contener la URL con la clave.
            log.warn("No se pudo consultar Last.fm.");
        }
        return List.of();
    }

    private List<ArtistaSimilar> leerArtistas(JsonNode artistas, int limite) {
        List<ArtistaSimilar> resultado = new ArrayList<>();
        for (JsonNode artista : artistas) {
            String nombre = artista.path("name").asText("").trim();
            double similitud = artista.path("match").asDouble(Double.NaN);
            if (!nombre.isBlank() && similitud >= 0 && similitud <= 1) {
                resultado.add(new ArtistaSimilar(nombre, similitud));
                if (resultado.size() == limite) {
                    break;
                }
            }
        }
        return List.copyOf(resultado);
    }
}
