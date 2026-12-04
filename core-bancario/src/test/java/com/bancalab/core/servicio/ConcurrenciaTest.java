package com.bancalab.core.servicio;

import static org.assertj.core.api.Assertions.assertThat;

import com.bancalab.core.Escenario;
import com.bancalab.core.comun.ErrorNegocio;
import com.bancalab.core.dominio.Cliente;
import com.bancalab.core.dominio.Cuenta;
import com.bancalab.core.servicio.TransferenciaServicio.Orden;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

/**
 * Lo que de verdad importa en un banco: muchas operaciones a la vez sobre la misma cuenta.
 * Sin bloqueos, dos hilos leerían el mismo saldo y se gastaría dinero que no existe.
 */
@SpringBootTest
@ActiveProfiles("test")
class ConcurrenciaTest {

    @Autowired TransferenciaServicio servicio;
    @Autowired Escenario escenario;

    @Test
    void veinteTransferenciasSimultaneasNoGastanDineroQueNoExiste() throws Exception {
        Cliente ana = escenario.cliente();
        Cuenta origen = escenario.cuenta(ana, "100.00", "10000");
        Cuenta destino = escenario.cuenta(escenario.cliente(), "0");

        // 20 transferencias de 10 € sobre un saldo de 100 €: solo pueden salir 10
        List<String> resultados = ejecutarALaVez(20, i -> () -> {
            try {
                servicio.transferir(ana.getId(), UUID.randomUUID().toString(),
                        new Orden(origen.getIban(), destino.getIban(), new BigDecimal("10.00"), "Carrera " + i));
                return "OK";
            } catch (ErrorNegocio e) {
                return e.getCodigo().name();
            }
        });

        assertThat(resultados).filteredOn("OK"::equals).hasSize(10);
        assertThat(resultados).filteredOn("SALDO_INSUFICIENTE"::equals).hasSize(10);
        assertThat(escenario.saldo(origen.getIban())).isEqualByComparingTo("0.00");
        assertThat(escenario.saldo(destino.getIban())).isEqualByComparingTo("100.00");
    }

    @Test
    void transferenciasCruzadasNoSeBloqueanEntreSi() throws Exception {
        Cliente ana = escenario.cliente();
        Cliente luis = escenario.cliente();
        Cuenta a = escenario.cuenta(ana, "500.00", "10000");
        Cuenta b = escenario.cuenta(luis, "500.00", "10000");

        // La mitad A→B y la otra mitad B→A a la vez: con un orden de bloqueo distinto habría interbloqueo
        List<String> resultados = ejecutarALaVez(20, i -> () -> {
            boolean ida = i % 2 == 0;
            servicio.transferir(ida ? ana.getId() : luis.getId(), UUID.randomUUID().toString(),
                    new Orden(ida ? a.getIban() : b.getIban(), ida ? b.getIban() : a.getIban(),
                            new BigDecimal("7.00"), "Cruce " + i));
            return "OK";
        });

        assertThat(resultados).containsOnly("OK").hasSize(20);
        // Mismo número de idas que de vueltas: los saldos quedan como al principio
        assertThat(escenario.saldo(a.getIban())).isEqualByComparingTo("500.00");
        assertThat(escenario.saldo(b.getIban())).isEqualByComparingTo("500.00");
    }

    private interface Tarea {
        Callable<String> para(int indice);
    }

    /** Lanza N tareas que arrancan exactamente a la vez (las retiene una "barrera"). */
    private static List<String> ejecutarALaVez(int n, Tarea tarea) throws Exception {
        ExecutorService hilos = Executors.newFixedThreadPool(n);
        CountDownLatch salida = new CountDownLatch(1);
        List<Future<String>> futuros = new ArrayList<>();
        for (int i = 0; i < n; i++) {
            Callable<String> trabajo = tarea.para(i);
            futuros.add(hilos.submit(() -> {
                salida.await();
                return trabajo.call();
            }));
        }
        salida.countDown();
        List<String> resultados = new ArrayList<>();
        for (Future<String> f : futuros) {
            resultados.add(f.get());
        }
        hilos.shutdown();
        return resultados;
    }
}
