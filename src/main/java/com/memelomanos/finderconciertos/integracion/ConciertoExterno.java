package com.memelomanos.finderconciertos.integracion;

import com.memelomanos.finderconciertos.model.Concierto;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

public record ConciertoExterno(
        String fuente,
        String idExterno,
        String artista,
        LocalDate fecha,
        String ciudad,
        String lugar,
        String urlCompra,
        String imagenUrl,
        BigDecimal latitud,
        BigDecimal longitud,
        BigDecimal precioMinimo,
        Concierto.Tipo tipo,
        List<String> artistas
) {
    public ConciertoExterno {
        tipo = tipo == null ? Concierto.Tipo.CONCIERTO : tipo;
        artistas = artistas == null ? List.of() : List.copyOf(artistas);
    }

    public ConciertoExterno(String fuente, String idExterno, String artista, LocalDate fecha,
            String ciudad, String lugar, String urlCompra, String imagenUrl,
            BigDecimal latitud, BigDecimal longitud, BigDecimal precioMinimo) {
        this(fuente, idExterno, artista, fecha, ciudad, lugar, urlCompra, imagenUrl,
                latitud, longitud, precioMinimo, Concierto.Tipo.CONCIERTO, List.of());
    }
}
