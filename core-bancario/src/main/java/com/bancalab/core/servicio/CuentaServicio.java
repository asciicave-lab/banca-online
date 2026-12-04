package com.bancalab.core.servicio;

import com.bancalab.core.comun.ErrorNegocio;
import com.bancalab.core.comun.ErrorNegocio.Codigo;
import com.bancalab.core.comun.Iban;
import com.bancalab.core.dominio.Cliente;
import com.bancalab.core.dominio.Cuenta;
import com.bancalab.core.dominio.Dinero;
import com.bancalab.core.dominio.Movimiento;
import com.bancalab.core.repositorio.ClienteRepositorio;
import com.bancalab.core.repositorio.CuentaRepositorio;
import com.bancalab.core.repositorio.MovimientoRepositorio;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class CuentaServicio {

    private static final String OFICINA_ONLINE = "0001";

    private final CuentaRepositorio cuentas;
    private final ClienteRepositorio clientes;
    private final MovimientoRepositorio movimientos;

    public CuentaServicio(CuentaRepositorio cuentas, ClienteRepositorio clientes, MovimientoRepositorio movimientos) {
        this.cuentas = cuentas;
        this.clientes = clientes;
        this.movimientos = movimientos;
    }

    public record PosicionGlobal(BigDecimal saldoTotal, List<Cuenta> cuentas) {}

    @Transactional(readOnly = true)
    public PosicionGlobal posicionGlobal(Long clienteId) {
        List<Cuenta> lista = cuentas.findByTitularIdOrderByCreadaEnAsc(clienteId);
        BigDecimal total = lista.stream()
                .filter(c -> c.getEstado() != Cuenta.Estado.CANCELADA)
                .map(Cuenta::getSaldo)
                .reduce(Dinero.cero(), BigDecimal::add);
        return new PosicionGlobal(total, lista);
    }

    /** Una cuenta del propio cliente. Las ajenas se tratan como inexistentes (no se revela que existen). */
    @Transactional(readOnly = true)
    public Cuenta cuentaPropia(Long clienteId, String iban) {
        return cuentas.findByIban(Iban.normalizar(iban))
                .filter(c -> c.perteneceA(clienteId))
                .orElseThrow(() -> new ErrorNegocio(Codigo.CUENTA_NO_ENCONTRADA, "No tienes ninguna cuenta con ese IBAN"));
    }

    @Transactional(readOnly = true)
    public Page<Movimiento> movimientos(Long clienteId, String iban, Instant desde, Instant hasta,
                                        Movimiento.Tipo tipo, int pagina, int tamano) {
        Cuenta cuenta = cuentaPropia(clienteId, iban);
        return movimientos.buscar(cuenta.getId(), desde, hasta, tipo, PageRequest.of(pagina, tamano));
    }

    @Transactional
    public Cuenta abrirCuenta(Long clienteId, String alias, BigDecimal limiteDiario) {
        Cliente titular = clientes.findById(clienteId)
                .orElseThrow(() -> new ErrorNegocio(Codigo.CLIENTE_NO_ENCONTRADO, "El cliente no existe"));
        String iban;
        do {
            iban = Iban.generar(OFICINA_ONLINE);
        } while (cuentas.existsByIban(iban));
        return cuentas.save(new Cuenta(iban, titular, alias, limiteDiario));
    }

    // ---------- Operaciones de gestor ----------

    @Transactional
    public Cuenta ingresoEnVentanilla(String iban, BigDecimal importe, String concepto) {
        Cuenta cuenta = cuentas.bloquearPorIban(List.of(Iban.normalizar(iban))).stream().findFirst()
                .orElseThrow(() -> new ErrorNegocio(Codigo.CUENTA_NO_ENCONTRADA, "La cuenta no existe"));
        BigDecimal cantidad = Dinero.positivo(importe);
        cuenta.ingresar(cantidad);
        movimientos.save(Movimiento.ingreso(cuenta, cantidad, concepto == null || concepto.isBlank() ? "Ingreso en efectivo" : concepto));
        return cuenta;
    }

    @Transactional
    public Cuenta cambiarBloqueo(String iban, boolean bloquear) {
        Cuenta cuenta = cuentas.findByIban(Iban.normalizar(iban))
                .orElseThrow(() -> new ErrorNegocio(Codigo.CUENTA_NO_ENCONTRADA, "La cuenta no existe"));
        if (bloquear) {
            cuenta.bloquear();
        } else {
            cuenta.desbloquear();
        }
        return cuenta;
    }

    @Transactional(readOnly = true)
    public List<Cliente> todosLosClientes() {
        return clientes.findAll();
    }

    @Transactional(readOnly = true)
    public List<Cuenta> cuentasDe(Long clienteId) {
        return cuentas.findByTitularIdOrderByCreadaEnAsc(clienteId);
    }
}
