package com.memelomanos.finderconciertos.integracion.lastfm;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.anything;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withException;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withServerError;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

import java.net.SocketTimeoutException;
import org.junit.jupiter.api.Test;
import org.springframework.core.io.ClassPathResource;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

class LastFmClienteTest {

    private static final String URL = "https://lastfm.test/2.0/";
    private final RestClient.Builder builder = RestClient.builder().baseUrl(URL);
    private final MockRestServiceServer servidor = MockRestServiceServer.bindTo(builder).build();
    private final LastFmCliente cliente = new LastFmCliente(builder.build(), "prueba");

    @Test
    void consultaConDiagonalYLeeLaSimilitud() {
        servidor.expect(requestTo(URL + "?method=artist.getSimilar&artist=AC%2FDC&limit=2&api_key=prueba&format=json"))
                .andRespond(withSuccess(new ClassPathResource("lastfm/similares.json"), MediaType.APPLICATION_JSON));

        assertThat(cliente.buscarSimilares("AC/DC", 2)).containsExactly(
                new ArtistaSimilar("Airbourne", 0.91), new ArtistaSimilar("Krokus", 0.73));
        servidor.verify();
    }

    @Test
    void sinClaveNoHacePeticiones() {
        assertThat(new LastFmCliente(builder.build(), "").buscarSimilares("Queen", 1)).isEmpty();
        assertThat(new LastFmCliente(builder.build(), null).buscarSimilares("Queen", 1)).isEmpty();
    }

    @Test
    void devuelveListaVaciaSiFallaElProveedor() {
        servidor.expect(anything()).andRespond(withServerError());
        servidor.expect(anything())
                .andRespond(withException(new SocketTimeoutException()));
        servidor.expect(anything())
                .andRespond(withSuccess("{\"error\":6}", MediaType.APPLICATION_JSON));

        assertThat(cliente.buscarSimilares("Queen", 1)).isEmpty();
        assertThat(cliente.buscarSimilares("Queen", 1)).isEmpty();
        assertThat(cliente.buscarSimilares("Queen", 1)).isEmpty();
        servidor.verify();
    }
}
