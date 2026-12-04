package com.bancalab.core.web;

import com.bancalab.core.seguridad.ClienteActual;
import com.bancalab.core.servicio.TransferenciaServicio;
import com.bancalab.core.servicio.TransferenciaServicio.Orden;
import com.bancalab.core.web.Dtos.Pagina;
import com.bancalab.core.web.Dtos.TransferenciaPeticion;
import com.bancalab.core.web.Dtos.TransferenciaRespuesta;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Pattern;
import java.net.URI;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/transferencias")
@Validated
@Tag(name = "Transferencias")
@SecurityRequirement(name = "bearer")
public class TransferenciaControlador {

    private final TransferenciaServicio servicio;

    public TransferenciaControlador(TransferenciaServicio servicio) {
        this.servicio = servicio;
    }

    @PostMapping
    @Operation(summary = "Ordena una transferencia",
            description = "Repetir la petición con la misma cabecera Idempotency-Key devuelve la transferencia original (200) sin volver a cobrarla.")
    public ResponseEntity<TransferenciaRespuesta> transferir(
            @AuthenticationPrincipal Jwt jwt,
            @Parameter(description = "Identificador único generado por el cliente (p. ej. un UUID)")
            @RequestHeader("Idempotency-Key") @Pattern(regexp = "[A-Za-z0-9-]{8,64}") String claveIdempotencia,
            @Valid @RequestBody TransferenciaPeticion peticion) {
        var resultado = servicio.transferir(ClienteActual.id(jwt), claveIdempotencia,
                new Orden(peticion.ibanOrigen(), peticion.ibanDestino(), peticion.importe(), peticion.concepto()));
        var cuerpo = TransferenciaRespuesta.de(resultado.transferencia());
        return ResponseEntity
                .status(resultado.repetida() ? HttpStatus.OK : HttpStatus.CREATED)
                .location(URI.create("/api/v1/transferencias/" + cuerpo.referencia()))
                .body(cuerpo);
    }

    @GetMapping
    @Operation(summary = "Historial de transferencias enviadas")
    public Pagina<TransferenciaRespuesta> historial(
            @AuthenticationPrincipal Jwt jwt,
            @RequestParam(defaultValue = "0") @Min(0) int pagina,
            @RequestParam(defaultValue = "20") @Min(1) @Max(100) int tamano) {
        return Pagina.de(servicio.historial(ClienteActual.id(jwt), PageRequest.of(pagina, tamano)),
                TransferenciaRespuesta::de);
    }
}
