
package com.memelomanos.finderconciertos.controller;

import com.memelomanos.finderconciertos.model.HistorialImportacionResponse;
import com.memelomanos.finderconciertos.security.UsuarioAutenticado;
import com.memelomanos.finderconciertos.service.HistorialService;
import org.springframework.http.MediaType;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

@RestController
@RequestMapping("/usuarios/me/historial")
public class HistorialController {

    private final HistorialService historialService;

    public HistorialController(HistorialService historialService) {
        this.historialService = historialService;
    }

    @PostMapping(
            value = "/spotify",
            consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public HistorialImportacionResponse importarSpotify(
            @RequestParam("archivos") List<MultipartFile> archivos,
            @AuthenticationPrincipal UsuarioAutenticado yo) {

        HistorialService.ResultadoImportacion resultado =
                historialService.importarSpotify(yo.id(), archivos);

        return new HistorialImportacionResponse(
                resultado.reproduccionesLeidas(),
                resultado.artistasGuardados());
    }
}
