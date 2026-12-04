package com.bancalab.gateway;

import com.nimbusds.jose.jwk.source.ImmutableSecret;
import java.time.Instant;
import java.util.Base64;
import java.util.List;
import javax.crypto.spec.SecretKeySpec;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.reactive.server.WebTestClient;
import reactor.core.publisher.Mono;
import reactor.netty.DisposableServer;
import reactor.netty.http.server.HttpServer;

/**
 * Pruebas del gateway con un "núcleo falso" (un pequeño servidor HTTP) detrás.
 * Así se comprueba el gateway aislado: rutas, seguridad, límites y cabeceras.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = "banca.limite.login-por-minuto=3")
class ApiGatewayApplicationTests {

    static final String SECRETO = "ZGVzYXJyb2xsby1zb2xvLW5vLXVzYXItZW4tcHJvZHVjY2lvbi0yNTYtYml0cyE=";

    /** Núcleo falso: responde siempre con el path y la cabecera X-Request-Id que le llegan. */
    static final DisposableServer NUCLEO_FALSO = HttpServer.create().port(0)
            .handle((req, res) -> res.header("Content-Type", "application/json")
                    .sendString(Mono.just("{\"path\":\"" + req.uri() + "\",\"requestId\":\""
                            + req.requestHeaders().get("X-Request-Id") + "\"}")))
            .bindNow();

    @DynamicPropertySource
    static void propiedades(DynamicPropertyRegistry registro) {
        registro.add("banca.core.url", () -> "http://localhost:" + NUCLEO_FALSO.port());
    }

    @AfterAll
    static void apagar() {
        NUCLEO_FALSO.disposeNow();
    }

    @Value("${local.server.port}")
    int puerto;

    WebTestClient cliente;

    @BeforeEach
    void preparar() {
        cliente = WebTestClient.bindToServer().baseUrl("http://localhost:" + puerto).build();
    }

    static String token(String... roles) {
        var clave = new SecretKeySpec(Base64.getDecoder().decode(SECRETO), "HmacSHA256");
        var claims = JwtClaimsSet.builder().issuer("bancalab").subject("ana@test.dev")
                .issuedAt(Instant.now()).expiresAt(Instant.now().plusSeconds(300))
                .claim("roles", List.of(roles)).build();
        return "Bearer " + new NimbusJwtEncoder(new ImmutableSecret<>(clave))
                .encode(JwtEncoderParameters.from(JwsHeader.with(MacAlgorithm.HS256).build(), claims)).getTokenValue();
    }

    @Test
    void sinTokenLaApiDevuelve401YNoLlegaAlNucleo() {
        cliente.get().uri("/api/v1/posicion-global").exchange().expectStatus().isUnauthorized();
    }

    @Test
    void conTokenValidoReenviaAlNucleoConIdDePeticion() {
        cliente.get().uri("/api/v1/posicion-global").header("Authorization", token("CLIENTE"))
                .exchange()
                .expectStatus().isOk()
                .expectHeader().exists("X-Request-Id")
                .expectHeader().valueEquals("Cache-Control", "no-store")
                .expectBody()
                .jsonPath("$.path").isEqualTo("/api/v1/posicion-global")
                .jsonPath("$.requestId").isNotEmpty();
    }

    @Test
    void respetaElIdDePeticionDelCliente() {
        cliente.get().uri("/api/v1/cuentas").header("Authorization", token("CLIENTE"))
                .header("X-Request-Id", "mi-peticion-1234")
                .exchange()
                .expectHeader().valueEquals("X-Request-Id", "mi-peticion-1234")
                .expectBody().jsonPath("$.requestId").isEqualTo("mi-peticion-1234");
    }

    @Test
    void tokenFirmadoConOtraClaveSeRechaza() {
        cliente.get().uri("/api/v1/posicion-global")
                .header("Authorization", "Bearer eyJhbGciOiJIUzI1NiJ9.eyJzdWIiOiJ4In0.firmafalsa")
                .exchange().expectStatus().isUnauthorized();
    }

    @Test
    void laZonaDeGestorExigeElRol() {
        cliente.get().uri("/api/v1/gestor/clientes").header("Authorization", token("CLIENTE"))
                .exchange().expectStatus().isForbidden();
        cliente.get().uri("/api/v1/gestor/clientes").header("Authorization", token("GESTOR"))
                .exchange().expectStatus().isOk();
    }

    @Test
    void elLoginTieneLimiteContraFuerzaBruta() {
        for (int i = 0; i < 3; i++) {
            cliente.post().uri("/api/v1/auth/login").exchange().expectStatus().isOk();
        }
        cliente.post().uri("/api/v1/auth/login").exchange()
                .expectStatus().isEqualTo(429)
                .expectHeader().exists("Retry-After")
                .expectBody().jsonPath("$.codigo").isEqualTo("DEMASIADAS_PETICIONES");
    }

    @Test
    void cabecerasDeSeguridad() {
        cliente.get().uri("/actuator/health").exchange()
                .expectStatus().isOk()
                .expectHeader().valueEquals("X-Frame-Options", "DENY")
                .expectHeader().exists("Content-Security-Policy");
    }
}
