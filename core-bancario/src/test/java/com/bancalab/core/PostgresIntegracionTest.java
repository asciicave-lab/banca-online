package com.bancalab.core;

import static org.assertj.core.api.Assertions.assertThat;

import com.bancalab.core.servicio.TransferenciaServicio;
import com.bancalab.core.servicio.TransferenciaServicio.Orden;
import java.math.BigDecimal;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;
import org.testcontainers.junit.jupiter.Testcontainers;

/**
 * Mismo código contra un PostgreSQL de verdad, levantado en Docker por Testcontainers.
 * Comprueba que las migraciones de Flyway y los bloqueos funcionan en la base de datos de producción.
 * Si el equipo no tiene Docker, el test se salta (en GitHub Actions sí se ejecuta).
 */
@Testcontainers(disabledWithoutDocker = true)
@SpringBootTest
@ActiveProfiles("test")
@Import(TestcontainersConfiguration.class)
class PostgresIntegracionTest {

    @Autowired Escenario escenario;
    @Autowired TransferenciaServicio servicio;

    @Test
    void migracionesYTransferenciaEnPostgres() {
        var ana = escenario.cliente();
        var origen = escenario.cuenta(ana, "300.00");
        var destino = escenario.cuenta(escenario.cliente(), "0");

        servicio.transferir(ana.getId(), "postgres-0001",
                new Orden(origen.getIban(), destino.getIban(), new BigDecimal("120.45"), "Prueba Postgres"));

        assertThat(escenario.saldo(origen.getIban())).isEqualByComparingTo("179.55");
        assertThat(escenario.saldo(destino.getIban())).isEqualByComparingTo("120.45");
    }
}
