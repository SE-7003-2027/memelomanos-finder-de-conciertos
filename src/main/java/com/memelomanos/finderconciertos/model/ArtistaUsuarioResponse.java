package com.memelomanos.finderconciertos.model;

import java.util.List;

public record ArtistaUsuarioResponse(
        String nombre,
        List<OrigenArtista> fuentes,
        int reproducciones,
        double peso
) {
}
