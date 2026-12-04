package com.bancalab.core.dominio;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "transferencias")
public class Transferencia {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true)
    private UUID referencia;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "cliente_id")
    private Cliente ordenante;

    @Column(name = "clave_idempotencia", nullable = false, length = 64)
    private String claveIdempotencia;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "cuenta_origen_id")
    private Cuenta origen;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "cuenta_destino_id")
    private Cuenta destino;

    @Column(nullable = false, precision = 15, scale = 2)
    private BigDecimal importe;

    @Column(nullable = false, length = 140)
    private String concepto;

    @Column(name = "creada_en", nullable = false)
    private Instant creadaEn;

    protected Transferencia() {
        // para JPA
    }

    public Transferencia(Cliente ordenante, String claveIdempotencia, Cuenta origen, Cuenta destino,
                         BigDecimal importe, String concepto) {
        this.referencia = UUID.randomUUID();
        this.ordenante = ordenante;
        this.claveIdempotencia = claveIdempotencia;
        this.origen = origen;
        this.destino = destino;
        this.importe = importe;
        this.concepto = concepto;
        this.creadaEn = Instant.now();
    }

    /** ¿Es la misma petición que la original? (para responder igual a un reintento) */
    public boolean mismaPeticion(String ibanOrigen, String ibanDestino, BigDecimal importe) {
        return origen.getIban().equals(ibanOrigen)
                && destino.getIban().equals(ibanDestino)
                && this.importe.compareTo(importe) == 0;
    }

    public Long getId() { return id; }
    public UUID getReferencia() { return referencia; }
    public Cliente getOrdenante() { return ordenante; }
    public String getClaveIdempotencia() { return claveIdempotencia; }
    public Cuenta getOrigen() { return origen; }
    public Cuenta getDestino() { return destino; }
    public BigDecimal getImporte() { return importe; }
    public String getConcepto() { return concepto; }
    public Instant getCreadaEn() { return creadaEn; }
}
