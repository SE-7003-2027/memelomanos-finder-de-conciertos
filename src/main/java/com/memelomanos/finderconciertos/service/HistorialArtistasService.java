package com.memelomanos.finderconciertos.service;

import com.memelomanos.finderconciertos.model.ArtistaRecomendacion;
import java.util.List;

public interface HistorialArtistasService {

    List<ArtistaRecomendacion> obtenerArtistasEscuchados(Long usuarioId);
}