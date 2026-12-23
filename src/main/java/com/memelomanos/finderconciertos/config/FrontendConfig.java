package com.memelomanos.finderconciertos.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.ViewControllerRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

/** Devuelve index.html en las rutas del frontend para que funcione al recargar. */
@Configuration
public class FrontendConfig implements WebMvcConfigurer {

    @Override
    public void addViewControllers(ViewControllerRegistry registry) {
        for (String ruta : new String[] {"/conciertos/{id}", "/registro", "/entrar", "/perfil"}) {
            registry.addViewController(ruta).setViewName("forward:/index.html");
        }
    }
}
