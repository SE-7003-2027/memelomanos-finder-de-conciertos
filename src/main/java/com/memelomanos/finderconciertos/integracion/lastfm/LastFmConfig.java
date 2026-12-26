package com.memelomanos.finderconciertos.integracion.lastfm;

import java.time.Duration;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.web.client.RestClient;

@Configuration
public class LastFmConfig {

    @Bean
    LastFmCliente lastFmCliente(@Value("${lastfm.api-url}") String url,
                                @Value("${lastfm.api-key}") String clave,
                                @Value("${lastfm.timeout}") Duration timeout) {
        SimpleClientHttpRequestFactory fabrica = new SimpleClientHttpRequestFactory();
        fabrica.setConnectTimeout(timeout);
        fabrica.setReadTimeout(timeout);
        RestClient cliente = RestClient.builder().baseUrl(url).requestFactory(fabrica).build();
        return new LastFmCliente(cliente, clave);
    }
}
