package com.bancalab.gateway.filtros;

import java.time.Clock;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Limitador de "cubo de fichas" (token bucket): cada clave tiene un cubo con N fichas que se
 * rellena a ritmo constante. Cada petición gasta una ficha; sin fichas, se rechaza.
 * Permite ráfagas cortas pero limita el ritmo medio. En memoria (una instancia); con varias
 * instancias se usaría Redis para compartir los contadores.
 */
public class LimitadorPeticiones {

    private final int capacidad;
    private final double fichasPorSegundo;
    private final Clock reloj;
    private final ConcurrentHashMap<String, Cubo> cubos = new ConcurrentHashMap<>();

    public LimitadorPeticiones(int capacidad, double fichasPorSegundo, Clock reloj) {
        this.capacidad = capacidad;
        this.fichasPorSegundo = fichasPorSegundo;
        this.reloj = reloj;
    }

    /** @return 0 si se permite; si no, los segundos que hay que esperar. */
    public long intentar(String clave) {
        if (cubos.size() > 50_000) {
            cubos.clear(); // protección básica de memoria
        }
        return cubos.computeIfAbsent(clave, k -> new Cubo(capacidad, reloj.millis())).intentar();
    }

    private final class Cubo {
        private double fichas;
        private long ultimaRecarga;

        Cubo(double fichas, long ahora) {
            this.fichas = fichas;
            this.ultimaRecarga = ahora;
        }

        synchronized long intentar() {
            long ahora = reloj.millis();
            fichas = Math.min(capacidad, fichas + (ahora - ultimaRecarga) / 1000.0 * fichasPorSegundo);
            ultimaRecarga = ahora;
            if (fichas >= 1) {
                fichas -= 1;
                return 0;
            }
            return (long) Math.ceil((1 - fichas) / fichasPorSegundo);
        }
    }
}
