package com.bancalab.gateway;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.cloud.gateway.route.RouteLocator;
import org.springframework.cloud.gateway.route.builder.RouteLocatorBuilder;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Tabla de rutas: qué peticiones se reenvían a qué servicio interno.
 * El navegador solo conoce el gateway (puerto 8080); el núcleo (8081) no se expone.
 */
@Configuration
public class Rutas {

    @Bean
    RouteLocator rutasBanca(RouteLocatorBuilder rutas, @Value("${banca.core.url}") String core) {
        return rutas.routes()
                .route("nucleo-api", r -> r.path("/api/v1/**")
                        .filters(f -> f.removeRequestHeader("Cookie")
                                .addResponseHeader("Cache-Control", "no-store")) // datos bancarios: nunca en caché
                        .uri(core))
                .route("nucleo-documentacion", r -> r.path("/v3/api-docs/**", "/swagger-ui/**", "/swagger-ui.html")
                        .uri(core))
                .build();
    }
}
