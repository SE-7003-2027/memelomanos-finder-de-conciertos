package com.memelomanos.finderconciertos.security;

import java.security.Principal;

public record UsuarioAutenticado(Long id, String correo) implements Principal {

    @Override
    public String getName() {
        return correo;
    }
}
