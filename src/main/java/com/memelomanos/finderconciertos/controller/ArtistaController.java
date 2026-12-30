package com.memelomanos.finderconciertos.controller;

import com.memelomanos.finderconciertos.integracion.soundcloud.ArtistaSoundCloud;
import com.memelomanos.finderconciertos.service.ArtistaService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class ArtistaController {

    private final ArtistaService artistaService;

    public ArtistaController(ArtistaService artistaService) {
        this.artistaService = artistaService;
    }

    // Nueva ruta para permitir caracteres como /.
    @GetMapping("/artistas/soundcloud")
    public ArtistaSoundCloud obtenerSoundCloud(@RequestParam String nombre) {
        return artistaService.obtenerSoundCloud(nombre);
    }

    //Ruta anterior.
    @Deprecated
    @GetMapping("/artistas/{nombre}/soundcloud")
    public ArtistaSoundCloud obtenerSoundCloudAntiguo(@PathVariable String nombre) {
        return artistaService.obtenerSoundCloud(nombre);
    }
}
