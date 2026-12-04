package com.bancalab.gateway.filtros;

import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.cloud.gateway.filter.GlobalFilter;
import org.springframework.core.Ordered;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

/**
 * Pone un identificador único a cada petición (X-Request-Id) y lo pasa al núcleo y a la respuesta.
 * Con él se puede seguir una operación de punta a punta en los logs de todos los servicios.
 */
@Component
public class IdPeticionFiltro implements GlobalFilter, Ordered {

    public static final String CABECERA = "X-Request-Id";
    private static final Logger log = LoggerFactory.getLogger(IdPeticionFiltro.class);

    @Override
    public Mono<Void> filter(ServerWebExchange exchange, GatewayFilterChain chain) {
        String recibido = exchange.getRequest().getHeaders().getFirst(CABECERA);
        // Solo se acepta un id razonable del cliente; si no, se genera uno nuevo
        String id = recibido != null && recibido.matches("[A-Za-z0-9-]{8,64}") ? recibido : UUID.randomUUID().toString();
        var peticion = exchange.getRequest().mutate().headers(h -> h.set(CABECERA, id)).build();
        exchange.getResponse().getHeaders().set(CABECERA, id);
        long inicio = System.nanoTime();
        return chain.filter(exchange.mutate().request(peticion).build())
                .doFinally(s -> log.info("{} {} {} -> {} ({} ms)", id, peticion.getMethod(), peticion.getPath(),
                        exchange.getResponse().getStatusCode(), (System.nanoTime() - inicio) / 1_000_000));
    }

    @Override
    public int getOrder() {
        return Ordered.HIGHEST_PRECEDENCE;
    }
}
