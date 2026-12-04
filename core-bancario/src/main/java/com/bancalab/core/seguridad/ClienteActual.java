package com.bancalab.core.seguridad;

import org.springframework.security.oauth2.jwt.Jwt;

/** Lee del token quién está haciendo la petición. */
public final class ClienteActual {

    private ClienteActual() {}

    public static Long id(Jwt jwt) {
        Object cid = jwt.getClaim("cid");
        if (cid instanceof Number numero) {
            return numero.longValue();
        }
        throw new IllegalStateException("El token no contiene el identificador del cliente");
    }
}
