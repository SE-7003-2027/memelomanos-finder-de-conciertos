package com.memelomanos.finderconciertos.integracion;

import com.memelomanos.finderconciertos.model.Concierto;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class ConciertoExternoTest {
    @Test
    void usaValoresPorDefectoCuandoElProveedorNoEnviaTipoNiCartel() {
        var evento = new ConciertoExterno("VIAGOGO", "vg-1", "Zoé", null,
                "CDMX", "Foro", null, null, null, null, null, null, null);

        assertThat(evento.tipo()).isEqualTo(Concierto.Tipo.CONCIERTO);
        assertThat(evento.artistas()).isEmpty();
    }
}
