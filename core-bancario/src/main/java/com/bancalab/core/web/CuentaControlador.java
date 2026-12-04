package com.bancalab.core.web;

import com.bancalab.core.dominio.Movimiento;
import com.bancalab.core.repositorio.ClienteRepositorio;
import com.bancalab.core.seguridad.ClienteActual;
import com.bancalab.core.servicio.CuentaServicio;
import com.bancalab.core.web.Dtos.ClienteRespuesta;
import com.bancalab.core.web.Dtos.CuentaRespuesta;
import com.bancalab.core.web.Dtos.MovimientoRespuesta;
import com.bancalab.core.web.Dtos.Pagina;
import com.bancalab.core.web.Dtos.PosicionGlobalRespuesta;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1")
@Validated
@Tag(name = "Cuentas")
@SecurityRequirement(name = "bearer")
public class CuentaControlador {

    private static final ZoneId ZONA = ZoneId.of("Europe/Madrid");

    private final CuentaServicio servicio;
    private final ClienteRepositorio clientes;

    public CuentaControlador(CuentaServicio servicio, ClienteRepositorio clientes) {
        this.servicio = servicio;
        this.clientes = clientes;
    }

    @GetMapping("/clientes/yo")
    @Operation(summary = "Datos del cliente que ha iniciado sesión")
    public ClienteRespuesta yo(@AuthenticationPrincipal Jwt jwt) {
        return clientes.findById(ClienteActual.id(jwt)).map(ClienteRespuesta::de).orElseThrow();
    }

    @GetMapping("/posicion-global")
    @Operation(summary = "Saldo total y resumen de todas las cuentas del cliente")
    public PosicionGlobalRespuesta posicionGlobal(@AuthenticationPrincipal Jwt jwt) {
        var posicion = servicio.posicionGlobal(ClienteActual.id(jwt));
        return new PosicionGlobalRespuesta(posicion.saldoTotal(), "EUR",
                posicion.cuentas().stream().map(CuentaRespuesta::de).toList());
    }

    @GetMapping("/cuentas/{iban}")
    @Operation(summary = "Detalle de una cuenta propia")
    public CuentaRespuesta cuenta(@AuthenticationPrincipal Jwt jwt, @PathVariable String iban) {
        return CuentaRespuesta.de(servicio.cuentaPropia(ClienteActual.id(jwt), iban));
    }

    @GetMapping("/cuentas/{iban}/movimientos")
    @Operation(summary = "Extracto de movimientos, filtrable por fechas y tipo")
    public Pagina<MovimientoRespuesta> movimientos(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable String iban,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate desde,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate hasta,
            @RequestParam(required = false) Movimiento.Tipo tipo,
            @RequestParam(defaultValue = "0") @Min(0) int pagina,
            @RequestParam(defaultValue = "20") @Min(1) @Max(100) int tamano) {
        Instant inicio = desde == null ? Instant.EPOCH : desde.atStartOfDay(ZONA).toInstant();
        Instant fin = hasta == null ? Instant.now().plusSeconds(60) : hasta.plusDays(1).atStartOfDay(ZONA).toInstant();
        var page = servicio.movimientos(ClienteActual.id(jwt), iban, inicio, fin, tipo, pagina, tamano);
        return Pagina.de(page, MovimientoRespuesta::de);
    }
}
