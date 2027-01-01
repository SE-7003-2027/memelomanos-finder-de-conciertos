package com.memelomanos.finderconciertos.integracion.historial;

import com.fasterxml.jackson.databind.MappingIterator;
import com.fasterxml.jackson.dataformat.csv.CsvMapper;
import com.fasterxml.jackson.dataformat.csv.CsvParser;
import java.io.IOException;
import java.io.ByteArrayInputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.Map;

import org.springframework.stereotype.Component;

@Component
public class LectorHistorialCsv implements LectorHistorial {
    private static final CsvMapper CSV = new CsvMapper().enable(CsvParser.Feature.WRAP_AS_ARRAY);

    @Override
    public boolean soporta(String nombreArchivo, byte[] contenido) {
        try (var filas = abrirFilas(contenido)) {
            return filas.hasNextValue() && esEncabezado(filas.nextValue());
        } catch (IOException e) {
            return false;
        }
    }

    @Override
    public Map<String, Integer> leer(byte[] contenido) throws IOException {
        try (var filas = abrirFilas(contenido)) {
            if (!filas.hasNextValue() || !esEncabezado(filas.nextValue())) {
                throw new IOException("El CSV debe comenzar con artista,reproducciones");
            }
            Map<String, Integer> artistas = new LinkedHashMap<>();
            while (filas.hasNextValue()) {
                String[] fila = filas.nextValue();
                if (fila.length != 2 || fila[0].isBlank()) {
                    throw new IOException("Cada fila debe tener un artista y sus reproducciones");
                }
                int cantidad = Integer.parseInt(fila[1].strip());
                if (cantidad < 0) {
                    throw new IOException("Las reproducciones no pueden ser negativas");
                }
                artistas.merge(fila[0].strip(), cantidad, Math::addExact);
            }
            return artistas;
        } catch (NumberFormatException | ArithmeticException e) {
            throw new IOException("Cantidad de reproducciones inválida", e);
        }
    }

    private MappingIterator<String[]> abrirFilas(byte[] contenido) throws IOException {
        var lector = new InputStreamReader(new ByteArrayInputStream(contenido), StandardCharsets.UTF_8.newDecoder());
        return CSV.readerFor(String[].class).readValues(lector);
    }

    private static boolean esEncabezado(String[] fila) {
        return fila.length == 2
                && ("artista".equals(fila[0]) || "\uFEFFartista".equals(fila[0]))
                && "reproducciones".equals(fila[1]);
    }
}
