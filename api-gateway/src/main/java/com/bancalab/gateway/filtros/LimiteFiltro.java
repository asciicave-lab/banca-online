package com.bancalab.gateway.filtros;

import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.server.reactive.ServerHttpRequest;
import org.springframework.security.core.context.ReactiveSecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;
import org.springframework.web.server.WebFilter;
import org.springframework.web.server.WebFilterChain;
import reactor.core.publisher.Mono;

/**
 * Límite de peticiones:
 *  - Inicio de sesión: pocas por minuto y por IP (frena ataques de fuerza bruta a contraseñas).
 *  - Resto de la API: por usuario autenticado (o por IP si no hay usuario).
 * Responde 429 Too Many Requests con la cabecera Retry-After, en formato Problem Details.
 */
@Component
public class LimiteFiltro implements WebFilter {

    private final LimitadorPeticiones login;
    private final LimitadorPeticiones api;

    public LimiteFiltro(@Value("${banca.limite.login-por-minuto:5}") int loginPorMinuto,
                        @Value("${banca.limite.api-por-segundo:20}") int apiPorSegundo) {
        Clock reloj = Clock.systemUTC();
        this.login = new LimitadorPeticiones(loginPorMinuto, loginPorMinuto / 60.0, reloj);
        this.api = new LimitadorPeticiones(apiPorSegundo * 2, apiPorSegundo, reloj);
    }

    @Override
    public Mono<Void> filter(ServerWebExchange exchange, WebFilterChain chain) {
        ServerHttpRequest peticion = exchange.getRequest();
        String ruta = peticion.getPath().value();
        if (!ruta.startsWith("/api/")) {
            return chain.filter(exchange);
        }
        if (HttpMethod.POST.equals(peticion.getMethod()) && ruta.equals("/api/v1/auth/login")) {
            return comprobar(login, "login:" + ip(peticion), exchange, chain);
        }
        return ReactiveSecurityContextHolder.getContext()
                .map(ctx -> "usuario:" + ctx.getAuthentication().getName())
                .defaultIfEmpty("ip:" + ip(peticion))
                .flatMap(clave -> comprobar(api, clave, exchange, chain));
    }

    private Mono<Void> comprobar(LimitadorPeticiones limitador, String clave, ServerWebExchange exchange,
                                 WebFilterChain chain) {
        long espera = limitador.intentar(clave);
        if (espera == 0) {
            return chain.filter(exchange);
        }
        var respuesta = exchange.getResponse();
        respuesta.setStatusCode(HttpStatus.TOO_MANY_REQUESTS);
        respuesta.getHeaders().set("Retry-After", String.valueOf(espera));
        respuesta.getHeaders().setContentType(MediaType.APPLICATION_PROBLEM_JSON);
        byte[] cuerpo = ("{\"type\":\"https://bancalab.dev/errores/demasiadas-peticiones\",\"title\":\"DEMASIADAS_PETICIONES\","
                + "\"status\":429,\"codigo\":\"DEMASIADAS_PETICIONES\",\"detail\":\"Demasiadas peticiones. Espera "
                + espera + " s y vuelve a intentarlo.\"}").getBytes(StandardCharsets.UTF_8);
        return respuesta.writeWith(Mono.just(respuesta.bufferFactory().wrap(cuerpo)));
    }

    private static String ip(ServerHttpRequest peticion) {
        InetSocketAddress remota = peticion.getRemoteAddress();
        return remota == null ? "desconocida" : remota.getAddress().getHostAddress();
    }
}
