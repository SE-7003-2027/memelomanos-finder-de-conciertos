package com.memelomanos.finderconciertos.integracion.historial;

import java.io.IOException;
import java.util.Map;

/**
 * Lee un historial de reproducciones y devuelve las reproducciones
 * agrupadas por nombre de artista.
 */
public interface LectorHistorial {

    boolean soporta(String nombreArchivo, byte[] contenido);

    Map<String, Integer> leer(byte[] contenido) throws IOException;
}