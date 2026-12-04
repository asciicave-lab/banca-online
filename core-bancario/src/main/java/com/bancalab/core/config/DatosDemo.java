package com.bancalab.core.config;

import com.bancalab.core.dominio.Cliente;
import com.bancalab.core.repositorio.ClienteRepositorio;
import com.bancalab.core.servicio.CuentaServicio;
import com.bancalab.core.servicio.TransferenciaServicio;
import java.math.BigDecimal;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;

/** Crea clientes y cuentas de ejemplo la primera vez (solo con el perfil "demo"). */
@Component
@Profile("demo")
public class DatosDemo implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(DatosDemo.class);

    private final ClienteRepositorio clientes;
    private final CuentaServicio cuentas;
    private final TransferenciaServicio transferencias;
    private final PasswordEncoder passwordEncoder;
    private final TransactionTemplate tx;

    public DatosDemo(ClienteRepositorio clientes, CuentaServicio cuentas, TransferenciaServicio transferencias,
                     PasswordEncoder passwordEncoder, TransactionTemplate tx) {
        this.clientes = clientes;
        this.cuentas = cuentas;
        this.transferencias = transferencias;
        this.passwordEncoder = passwordEncoder;
        this.tx = tx;
    }

    @Override
    public void run(ApplicationArguments args) {
        if (clientes.count() > 0) {
            return;
        }
        tx.executeWithoutResult(estado -> {
            Cliente ana = cliente("12345678Z", "Ana García López", "ana@bancalab.dev", Cliente.Rol.CLIENTE);
            Cliente luis = cliente("87654321X", "Luis Martín Ruiz", "luis@bancalab.dev", Cliente.Rol.CLIENTE);
            cliente("11111111H", "Gestora de oficina", "gestor@bancalab.dev", Cliente.Rol.GESTOR);

            var nomina = cuentas.abrirCuenta(ana.getId(), "Cuenta nómina", new BigDecimal("3000"));
            var ahorro = cuentas.abrirCuenta(ana.getId(), "Ahorro", new BigDecimal("1000"));
            var luisCuenta = cuentas.abrirCuenta(luis.getId(), "Cuenta online", new BigDecimal("2000"));

            cuentas.ingresoEnVentanilla(nomina.getIban(), new BigDecimal("2450.00"), "Nómina noviembre");
            cuentas.ingresoEnVentanilla(ahorro.getIban(), new BigDecimal("8000.00"), "Traspaso inicial");
            cuentas.ingresoEnVentanilla(luisCuenta.getIban(), new BigDecimal("640.50"), "Ingreso en efectivo");

            transferencias.transferir(ana.getId(), "demo-0001", new TransferenciaServicio.Orden(
                    nomina.getIban(), luisCuenta.getIban(), new BigDecimal("35.90"), "Cena del viernes"));
            transferencias.transferir(luis.getId(), "demo-0002", new TransferenciaServicio.Orden(
                    luisCuenta.getIban(), nomina.getIban(), new BigDecimal("120.00"), "Entradas concierto"));
        });
        log.info("Datos de ejemplo creados. Usuarios: ana@bancalab.dev, luis@bancalab.dev, gestor@bancalab.dev (contraseña: demo1234)");
    }

    private Cliente cliente(String dni, String nombre, String email, Cliente.Rol rol) {
        return clientes.save(new Cliente(dni, nombre, email, passwordEncoder.encode("demo1234"), rol));
    }
}
