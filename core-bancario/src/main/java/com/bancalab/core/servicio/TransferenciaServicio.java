package com.bancalab.core.servicio;

import com.bancalab.core.comun.ErrorNegocio;
import com.bancalab.core.comun.ErrorNegocio.Codigo;
import com.bancalab.core.comun.Iban;
import com.bancalab.core.dominio.Cuenta;
import com.bancalab.core.dominio.Dinero;
import com.bancalab.core.dominio.Movimiento;
import com.bancalab.core.dominio.Transferencia;
import com.bancalab.core.repositorio.ClienteRepositorio;
import com.bancalab.core.repositorio.CuentaRepositorio;
import com.bancalab.core.repositorio.MovimientoRepositorio;
import com.bancalab.core.repositorio.TransferenciaRepositorio;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.Optional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Transferencias entre cuentas del banco.
 *
 * Garantías:
 *  - Atomicidad: cargo, abono, movimientos y registro se guardan juntos o no se guarda nada.
 *  - Sin carreras: las dos cuentas se bloquean (SELECT … FOR UPDATE) en orden fijo.
 *  - Idempotencia: repetir la petición con la misma clave devuelve la transferencia original sin cobrar dos veces.
 */
@Service
public class TransferenciaServicio {

    private static final Logger log = LoggerFactory.getLogger(TransferenciaServicio.class);
    private static final ZoneId ZONA_BANCO = ZoneId.of("Europe/Madrid");

    private final CuentaRepositorio cuentas;
    private final ClienteRepositorio clientes;
    private final TransferenciaRepositorio transferencias;
    private final MovimientoRepositorio movimientos;
    private final Clock reloj;

    public TransferenciaServicio(CuentaRepositorio cuentas, ClienteRepositorio clientes,
                                 TransferenciaRepositorio transferencias, MovimientoRepositorio movimientos,
                                 Clock reloj) {
        this.cuentas = cuentas;
        this.clientes = clientes;
        this.transferencias = transferencias;
        this.movimientos = movimientos;
        this.reloj = reloj;
    }

    public record Orden(String ibanOrigen, String ibanDestino, BigDecimal importe, String concepto) {}

    public record Resultado(Transferencia transferencia, boolean repetida) {}

    @Transactional
    public Resultado transferir(Long clienteId, String claveIdempotencia, Orden orden) {
        String origenIban = Iban.normalizar(orden.ibanOrigen());
        String destinoIban = Iban.normalizar(orden.ibanDestino());
        BigDecimal importe = Dinero.positivo(orden.importe());

        // 1. ¿Es un reintento de una transferencia ya hecha?
        Optional<Transferencia> previa = transferencias.findByOrdenanteIdAndClaveIdempotencia(clienteId, claveIdempotencia);
        if (previa.isPresent()) {
            if (!previa.get().mismaPeticion(origenIban, destinoIban, importe)) {
                throw new ErrorNegocio(Codigo.CLAVE_IDEMPOTENCIA_REUTILIZADA,
                        "La clave de idempotencia ya se usó para otra transferencia distinta");
            }
            return new Resultado(previa.get(), true);
        }

        // 2. Validaciones que no necesitan bloquear nada
        if (!Iban.esValido(destinoIban)) {
            throw new ErrorNegocio(Codigo.IBAN_NO_VALIDO, "El IBAN de destino no es válido");
        }
        if (origenIban.equals(destinoIban)) {
            throw new ErrorNegocio(Codigo.MISMA_CUENTA, "La cuenta de origen y la de destino son la misma");
        }

        // 3. Bloqueo de las dos cuentas (orden fijo por id)
        List<Cuenta> bloqueadas = cuentas.bloquearPorIban(List.of(origenIban, destinoIban));
        Cuenta origen = buscar(bloqueadas, origenIban)
                .filter(c -> c.perteneceA(clienteId))
                // Si la cuenta no es suya respondemos "no existe": no revelamos cuentas ajenas
                .orElseThrow(() -> new ErrorNegocio(Codigo.CUENTA_NO_ENCONTRADA, "No tienes ninguna cuenta con ese IBAN"));
        Cuenta destino = buscar(bloqueadas, destinoIban)
                .orElseThrow(() -> new ErrorNegocio(Codigo.CUENTA_NO_ENCONTRADA,
                        "La cuenta de destino no existe en BancaLab"));

        // 4. Límite diario (contando desde las 00:00 hora de Madrid)
        var inicioDelDia = LocalDate.now(reloj.withZone(ZONA_BANCO)).atStartOfDay(ZONA_BANCO).toInstant();
        BigDecimal enviadoHoy = transferencias.totalEnviadoDesde(origen.getId(), inicioDelDia);
        if (enviadoHoy.add(importe).compareTo(origen.getLimiteDiario()) > 0) {
            BigDecimal disponible = origen.getLimiteDiario().subtract(enviadoHoy).max(Dinero.cero());
            throw new ErrorNegocio(Codigo.LIMITE_DIARIO_SUPERADO,
                    "Supera el límite diario de transferencias. Disponible hoy: " + disponible + " EUR");
        }

        // 5. Mover el dinero (las reglas de saldo y estado están en la propia Cuenta)
        origen.retirar(importe);
        destino.ingresar(importe);

        var transferencia = transferencias.save(new Transferencia(
                clientes.getReferenceById(clienteId), claveIdempotencia, origen, destino, importe,
                orden.concepto() == null || orden.concepto().isBlank() ? "Transferencia" : orden.concepto().strip()));
        movimientos.save(Movimiento.emitida(transferencia));
        movimientos.save(Movimiento.recibida(transferencia));

        log.info("Transferencia {} de {} EUR {} -> {}", transferencia.getReferencia(), importe,
                Iban.formatear(origenIban), Iban.formatear(destinoIban));
        return new Resultado(transferencia, false);
    }

    @Transactional(readOnly = true)
    public Page<Transferencia> historial(Long clienteId, Pageable pagina) {
        return transferencias.findByOrdenanteIdOrderByCreadaEnDesc(clienteId, pagina);
    }

    private static Optional<Cuenta> buscar(List<Cuenta> lista, String iban) {
        return lista.stream().filter(c -> c.getIban().equals(iban)).findFirst();
    }
}
