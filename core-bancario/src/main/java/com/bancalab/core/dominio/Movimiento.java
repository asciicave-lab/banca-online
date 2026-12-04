package com.bancalab.core.dominio;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.Instant;

/** Apunte en el extracto de una cuenta. Es inmutable: los movimientos nunca se editan ni se borran. */
@Entity
@Table(name = "movimientos")
public class Movimiento {

    public enum Tipo { INGRESO, TRANSFERENCIA_EMITIDA, TRANSFERENCIA_RECIBIDA }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "cuenta_id")
    private Cuenta cuenta;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private Tipo tipo;

    /** Con signo: negativo si sale dinero de la cuenta. */
    @Column(nullable = false, precision = 15, scale = 2)
    private BigDecimal importe;

    @Column(name = "saldo_resultante", nullable = false, precision = 15, scale = 2)
    private BigDecimal saldoResultante;

    @Column(nullable = false, length = 140)
    private String concepto;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "transferencia_id")
    private Transferencia transferencia;

    @Column(name = "creado_en", nullable = false)
    private Instant creadoEn;

    protected Movimiento() {
        // para JPA
    }

    private Movimiento(Cuenta cuenta, Tipo tipo, BigDecimal importe, String concepto, Transferencia transferencia) {
        this.cuenta = cuenta;
        this.tipo = tipo;
        this.importe = importe;
        this.saldoResultante = cuenta.getSaldo();
        this.concepto = concepto;
        this.transferencia = transferencia;
        this.creadoEn = Instant.now();
    }

    public static Movimiento ingreso(Cuenta cuenta, BigDecimal importe, String concepto) {
        return new Movimiento(cuenta, Tipo.INGRESO, importe, concepto, null);
    }

    public static Movimiento emitida(Transferencia t) {
        return new Movimiento(t.getOrigen(), Tipo.TRANSFERENCIA_EMITIDA, t.getImporte().negate(), t.getConcepto(), t);
    }

    public static Movimiento recibida(Transferencia t) {
        return new Movimiento(t.getDestino(), Tipo.TRANSFERENCIA_RECIBIDA, t.getImporte(), t.getConcepto(), t);
    }

    public Long getId() { return id; }
    public Cuenta getCuenta() { return cuenta; }
    public Tipo getTipo() { return tipo; }
    public BigDecimal getImporte() { return importe; }
    public BigDecimal getSaldoResultante() { return saldoResultante; }
    public String getConcepto() { return concepto; }
    public Transferencia getTransferencia() { return transferencia; }
    public Instant getCreadoEn() { return creadoEn; }
}
