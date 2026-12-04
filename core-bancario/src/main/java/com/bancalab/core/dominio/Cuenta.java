package com.bancalab.core.dominio;

import com.bancalab.core.comun.ErrorNegocio;
import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.Instant;

/**
 * Cuenta bancaria. Las reglas que protegen el saldo viven aquí (modelo de dominio rico):
 * ningún servicio puede dejar el saldo en negativo ni mover dinero de una cuenta bloqueada.
 */
@Entity
@Table(name = "cuentas")
public class Cuenta {

    public enum Estado { ACTIVA, BLOQUEADA, CANCELADA }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true, length = 34)
    private String iban;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "cliente_id")
    private Cliente titular;

    @Column(nullable = false, length = 60)
    private String alias;

    @Column(nullable = false, precision = 15, scale = 2)
    private BigDecimal saldo;

    @Column(nullable = false, length = 3)
    private String moneda;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private Estado estado;

    @Column(name = "limite_diario", nullable = false, precision = 15, scale = 2)
    private BigDecimal limiteDiario;

    /** Bloqueo optimista: detecta dos escrituras simultáneas sobre la misma cuenta. */
    @Version
    private long version;

    @Column(name = "creada_en", nullable = false)
    private Instant creadaEn;

    protected Cuenta() {
        // para JPA
    }

    public Cuenta(String iban, Cliente titular, String alias, BigDecimal limiteDiario) {
        this.iban = iban;
        this.titular = titular;
        this.alias = alias;
        this.saldo = Dinero.cero();
        this.moneda = "EUR";
        this.estado = Estado.ACTIVA;
        this.limiteDiario = Dinero.normalizar(limiteDiario);
        this.creadaEn = Instant.now();
    }

    public void ingresar(BigDecimal importe) {
        comprobarOperativa();
        this.saldo = this.saldo.add(Dinero.positivo(importe));
    }

    public void retirar(BigDecimal importe) {
        comprobarOperativa();
        BigDecimal cantidad = Dinero.positivo(importe);
        if (saldo.compareTo(cantidad) < 0) {
            throw new ErrorNegocio(ErrorNegocio.Codigo.SALDO_INSUFICIENTE,
                    "Saldo insuficiente en la cuenta " + iban);
        }
        this.saldo = this.saldo.subtract(cantidad);
    }

    public void bloquear() { this.estado = Estado.BLOQUEADA; }

    public void desbloquear() {
        if (estado == Estado.CANCELADA) {
            throw new ErrorNegocio(ErrorNegocio.Codigo.CUENTA_NO_OPERATIVA, "Una cuenta cancelada no se puede reactivar");
        }
        this.estado = Estado.ACTIVA;
    }

    private void comprobarOperativa() {
        if (estado != Estado.ACTIVA) {
            throw new ErrorNegocio(ErrorNegocio.Codigo.CUENTA_NO_OPERATIVA,
                    "La cuenta " + iban + " está " + estado.name().toLowerCase());
        }
    }

    public boolean perteneceA(Long clienteId) { return titular.getId().equals(clienteId); }

    public Long getId() { return id; }
    public String getIban() { return iban; }
    public Cliente getTitular() { return titular; }
    public String getAlias() { return alias; }
    public BigDecimal getSaldo() { return saldo; }
    public String getMoneda() { return moneda; }
    public Estado getEstado() { return estado; }
    public BigDecimal getLimiteDiario() { return limiteDiario; }
    public Instant getCreadaEn() { return creadaEn; }
}
