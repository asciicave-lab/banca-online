package com.bancalab.core.web;

import com.bancalab.core.comun.Iban;
import com.bancalab.core.dominio.Cliente;
import com.bancalab.core.dominio.Cuenta;
import com.bancalab.core.dominio.Movimiento;
import com.bancalab.core.dominio.Transferencia;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import java.util.function.Function;
import org.springframework.data.domain.Page;

/**
 * Objetos que entran y salen por la API (records inmutables).
 * Las entidades JPA nunca se devuelven directamente: así la API no cambia si cambia la base de datos.
 */
public final class Dtos {

    private Dtos() {}

    // ---------- Peticiones ----------

    public record LoginPeticion(
            @NotBlank @Email String email,
            @NotBlank String password) {}

    public record TransferenciaPeticion(
            @NotBlank String ibanOrigen,
            @NotBlank String ibanDestino,
            @NotNull @DecimalMin(value = "0.01") @Digits(integer = 13, fraction = 2) BigDecimal importe,
            @Size(max = 140) String concepto) {}

    public record IngresoPeticion(
            @NotNull @DecimalMin(value = "0.01") @Digits(integer = 13, fraction = 2) BigDecimal importe,
            @Size(max = 140) String concepto) {}

    public record BloqueoPeticion(boolean bloqueada) {}

    // ---------- Respuestas ----------

    public record SesionRespuesta(String accessToken, String tokenType, Instant expira, ClienteRespuesta cliente) {}

    public record ClienteRespuesta(Long id, String nombre, String email, String rol) {
        public static ClienteRespuesta de(Cliente c) {
            return new ClienteRespuesta(c.getId(), c.getNombre(), c.getEmail(), c.getRol().name());
        }
    }

    public record CuentaRespuesta(String iban, String ibanFormateado, String alias, BigDecimal saldo,
                                  String moneda, String estado, BigDecimal limiteDiario) {
        public static CuentaRespuesta de(Cuenta c) {
            return new CuentaRespuesta(c.getIban(), Iban.formatear(c.getIban()), c.getAlias(), c.getSaldo(),
                    c.getMoneda(), c.getEstado().name(), c.getLimiteDiario());
        }
    }

    public record PosicionGlobalRespuesta(BigDecimal saldoTotal, String moneda, List<CuentaRespuesta> cuentas) {}

    public record MovimientoRespuesta(Long id, String tipo, BigDecimal importe, BigDecimal saldoResultante,
                                      String concepto, UUID referenciaTransferencia, Instant fecha) {
        public static MovimientoRespuesta de(Movimiento m) {
            return new MovimientoRespuesta(m.getId(), m.getTipo().name(), m.getImporte(), m.getSaldoResultante(),
                    m.getConcepto(), m.getTransferencia() == null ? null : m.getTransferencia().getReferencia(),
                    m.getCreadoEn());
        }
    }

    public record TransferenciaRespuesta(UUID referencia, String ibanOrigen, String ibanDestino,
                                         String beneficiario, BigDecimal importe, String concepto,
                                         Instant fecha, String estado) {
        public static TransferenciaRespuesta de(Transferencia t) {
            return new TransferenciaRespuesta(t.getReferencia(), t.getOrigen().getIban(), t.getDestino().getIban(),
                    t.getDestino().getTitular().getNombre(), t.getImporte(), t.getConcepto(), t.getCreadaEn(),
                    "COMPLETADA");
        }
    }

    public record Pagina<T>(List<T> elementos, int pagina, int tamano, long total, int totalPaginas) {
        public static <E, T> Pagina<T> de(Page<E> page, Function<E, T> mapeo) {
            return new Pagina<>(page.getContent().stream().map(mapeo).toList(), page.getNumber(), page.getSize(),
                    page.getTotalElements(), page.getTotalPages());
        }
    }
}
