package com.memelomanos.finderconciertos.integracion.historial;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.core.io.ClassPathResource;

class LectorHistorialCsvTest {
    private final LectorHistorialCsv lector = new LectorHistorialCsv();

    @Test
    void leeElEjemploConAcentos() throws Exception {
        var archivo = new ClassPathResource("historial/valido.csv").getContentAsByteArray();
        assertThat(lector.soporta("valido.csv", archivo)).isTrue();
        assertThat(lector.leer(archivo)).isEqualTo(Map.of("J. Cole", 30, "RauwAlejandroVEVO", 18, "ROSÉ", 12));
    }

    @Test
    void rechazaElEjemploSinEncabezado() throws Exception {
        var archivo = new ClassPathResource("historial/sin-encabezado.csv").getContentAsByteArray();
        assertThat(lector.soporta("sin-encabezado.csv", archivo)).isFalse();
        assertThatThrownBy(() -> lector.leer(archivo)).isInstanceOf(IOException.class)
                .hasMessageContaining("artista,reproducciones");
    }

    @Test
    void sumaLasFilasDelMismoArtistaAunqueElNombreContengaUnaComa() throws IOException {
        String csv = "artista,reproducciones\n\"Uno, Dos\",2\n\"Uno, Dos\",3\n";
        var archivo = csv.getBytes(StandardCharsets.UTF_8);
        assertThat(lector.leer(archivo)).isEqualTo(Map.of("Uno, Dos", 5));
    }

    @Test
    void rechazaUnTotalQueNoCabeEnUnEntero() {
        byte[] archivo = "artista,reproducciones\nZoé,2147483647\nZoé,1\n".getBytes(StandardCharsets.UTF_8);
        assertThatThrownBy(() -> lector.leer(archivo)).isInstanceOf(IOException.class)
                .hasMessageContaining("Cantidad de reproducciones inválida");
    }
}
