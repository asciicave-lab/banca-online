package com.bancalab.core.dominio;

import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(name = "clientes")
public class Cliente {

    public enum Rol { CLIENTE, GESTOR }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true, length = 9)
    private String dni;

    @Column(nullable = false, length = 120)
    private String nombre;

    @Column(nullable = false, unique = true)
    private String email;

    @Column(name = "password_hash", nullable = false, length = 100)
    private String passwordHash;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private Rol rol;

    @Column(nullable = false)
    private boolean activo = true;

    @Column(name = "creado_en", nullable = false)
    private Instant creadoEn;

    protected Cliente() {
        // para JPA
    }

    public Cliente(String dni, String nombre, String email, String passwordHash, Rol rol) {
        this.dni = dni;
        this.nombre = nombre;
        this.email = email.toLowerCase();
        this.passwordHash = passwordHash;
        this.rol = rol;
        this.creadoEn = Instant.now();
    }

    public Long getId() { return id; }
    public String getDni() { return dni; }
    public String getNombre() { return nombre; }
    public String getEmail() { return email; }
    public String getPasswordHash() { return passwordHash; }
    public Rol getRol() { return rol; }
    public boolean isActivo() { return activo; }
    public Instant getCreadoEn() { return creadoEn; }
}
