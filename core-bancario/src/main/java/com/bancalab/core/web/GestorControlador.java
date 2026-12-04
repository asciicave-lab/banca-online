package com.bancalab.core.web;

import com.bancalab.core.servicio.CuentaServicio;
import com.bancalab.core.web.Dtos.BloqueoPeticion;
import com.bancalab.core.web.Dtos.ClienteRespuesta;
import com.bancalab.core.web.Dtos.CuentaRespuesta;
import com.bancalab.core.web.Dtos.IngresoPeticion;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Operaciones de oficina. Solo para el rol GESTOR (ver ConfiguracionSeguridad). */
@RestController
@RequestMapping("/api/v1/gestor")
@Tag(name = "Gestor")
@SecurityRequirement(name = "bearer")
public class GestorControlador {

    private final CuentaServicio servicio;

    public GestorControlador(CuentaServicio servicio) {
        this.servicio = servicio;
    }

    public record ClienteConCuentas(ClienteRespuesta cliente, List<CuentaRespuesta> cuentas) {}

    @GetMapping("/clientes")
    @Operation(summary = "Todos los clientes con sus cuentas")
    public List<ClienteConCuentas> clientes() {
        return servicio.todosLosClientes().stream()
                .map(c -> new ClienteConCuentas(ClienteRespuesta.de(c),
                        servicio.cuentasDe(c.getId()).stream().map(CuentaRespuesta::de).toList()))
                .toList();
    }

    @PostMapping("/cuentas/{iban}/ingresos")
    @Operation(summary = "Ingreso en efectivo en ventanilla")
    public CuentaRespuesta ingreso(@PathVariable String iban, @Valid @RequestBody IngresoPeticion peticion) {
        return CuentaRespuesta.de(servicio.ingresoEnVentanilla(iban, peticion.importe(), peticion.concepto()));
    }

    @PutMapping("/cuentas/{iban}/bloqueo")
    @Operation(summary = "Bloquea o desbloquea una cuenta")
    public CuentaRespuesta bloqueo(@PathVariable String iban, @RequestBody BloqueoPeticion peticion) {
        return CuentaRespuesta.de(servicio.cambiarBloqueo(iban, peticion.bloqueada()));
    }
}
