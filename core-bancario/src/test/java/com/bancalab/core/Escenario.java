package com.bancalab.core;

import com.bancalab.core.dominio.Cliente;
import com.bancalab.core.dominio.Cuenta;
import com.bancalab.core.repositorio.ClienteRepositorio;
import com.bancalab.core.repositorio.CuentaRepositorio;
import com.bancalab.core.seguridad.AutenticacionServicio;
import com.bancalab.core.servicio.CuentaServicio;
import java.math.BigDecimal;
import java.util.concurrent.ThreadLocalRandom;
import java.util.concurrent.atomic.AtomicInteger;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

/** Crea datos de prueba independientes en cada test (emails y DNI únicos). */
@Component
public class Escenario {

    public static final String PASSWORD = "secreto123";
    private static final AtomicInteger CONTADOR = new AtomicInteger();

    private final ClienteRepositorio clientes;
    private final CuentaRepositorio cuentas;
    private final CuentaServicio cuentaServicio;
    private final PasswordEncoder passwordEncoder;
    private final AutenticacionServicio autenticacion;

    public Escenario(ClienteRepositorio clientes, CuentaRepositorio cuentas, CuentaServicio cuentaServicio,
                     PasswordEncoder passwordEncoder, AutenticacionServicio autenticacion) {
        this.clientes = clientes;
        this.cuentas = cuentas;
        this.cuentaServicio = cuentaServicio;
        this.passwordEncoder = passwordEncoder;
        this.autenticacion = autenticacion;
    }

    public Cliente cliente(Cliente.Rol rol) {
        int n = CONTADOR.incrementAndGet();
        String dni = String.format("%08dT", ThreadLocalRandom.current().nextInt(10_000_000, 99_999_999));
        return clientes.save(new Cliente(dni, "Cliente " + n, "cliente" + n + "-" + System.nanoTime() + "@test.dev",
                passwordEncoder.encode(PASSWORD), rol));
    }

    public Cliente cliente() {
        return cliente(Cliente.Rol.CLIENTE);
    }

    public Cuenta cuenta(Cliente titular, String saldoInicial, String limiteDiario) {
        Cuenta cuenta = cuentaServicio.abrirCuenta(titular.getId(), "Cuenta de prueba", new BigDecimal(limiteDiario));
        if (new BigDecimal(saldoInicial).signum() > 0) {
            cuentaServicio.ingresoEnVentanilla(cuenta.getIban(), new BigDecimal(saldoInicial), "Saldo inicial");
        }
        return cuentas.findByIban(cuenta.getIban()).orElseThrow();
    }

    public Cuenta cuenta(Cliente titular, String saldoInicial) {
        return cuenta(titular, saldoInicial, "5000");
    }

    public BigDecimal saldo(String iban) {
        return cuentas.findByIban(iban).orElseThrow().getSaldo();
    }

    public String token(Cliente cliente) {
        return "Bearer " + autenticacion.iniciarSesion(cliente.getEmail(), PASSWORD).token();
    }
}
