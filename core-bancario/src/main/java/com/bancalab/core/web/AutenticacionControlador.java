package com.bancalab.core.web;

import com.bancalab.core.seguridad.AutenticacionServicio;
import com.bancalab.core.web.Dtos.ClienteRespuesta;
import com.bancalab.core.web.Dtos.LoginPeticion;
import com.bancalab.core.web.Dtos.SesionRespuesta;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/auth")
@Tag(name = "Autenticación")
public class AutenticacionControlador {

    private final AutenticacionServicio autenticacion;

    public AutenticacionControlador(AutenticacionServicio autenticacion) {
        this.autenticacion = autenticacion;
    }

    @PostMapping("/login")
    @Operation(summary = "Inicia sesión y devuelve un token JWT")
    public SesionRespuesta login(@Valid @RequestBody LoginPeticion peticion) {
        var sesion = autenticacion.iniciarSesion(peticion.email(), peticion.password());
        return new SesionRespuesta(sesion.token(), "Bearer", sesion.expira(), ClienteRespuesta.de(sesion.cliente()));
    }
}
