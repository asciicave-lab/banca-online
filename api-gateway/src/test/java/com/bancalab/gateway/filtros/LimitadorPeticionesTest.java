package com.bancalab.gateway.filtros;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import org.junit.jupiter.api.Test;

class LimitadorPeticionesTest {

    /** Reloj que avanza solo cuando el test lo dice: así se prueba el tiempo sin esperar. */
    static final class RelojManual extends Clock {
        Instant ahora = Instant.parse("2026-01-01T10:00:00Z");
        void avanzar(Duration d) { ahora = ahora.plus(d); }
        @Override public ZoneOffset getZone() { return ZoneOffset.UTC; }
        @Override public Clock withZone(java.time.ZoneId zone) { return this; }
        @Override public Instant instant() { return ahora; }
    }

    @Test
    void permiteRafagaYLuegoLimita() {
        var reloj = new RelojManual();
        var limitador = new LimitadorPeticiones(3, 1, reloj);

        assertThat(limitador.intentar("ana")).isZero();
        assertThat(limitador.intentar("ana")).isZero();
        assertThat(limitador.intentar("ana")).isZero();
        assertThat(limitador.intentar("ana")).isEqualTo(1); // espera 1 s

        assertThat(limitador.intentar("luis")).isZero(); // cada clave tiene su propio cubo

        reloj.avanzar(Duration.ofSeconds(1));
        assertThat(limitador.intentar("ana")).isZero();
    }

    @Test
    void nuncaAcumulaMasQueLaCapacidad() {
        var reloj = new RelojManual();
        var limitador = new LimitadorPeticiones(2, 1, reloj);
        reloj.avanzar(Duration.ofHours(1));
        assertThat(limitador.intentar("x")).isZero();
        assertThat(limitador.intentar("x")).isZero();
        assertThat(limitador.intentar("x")).isPositive();
    }
}
