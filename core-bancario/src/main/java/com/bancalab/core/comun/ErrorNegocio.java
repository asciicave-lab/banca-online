package com.bancalab.core.comun;

import org.springframework.http.HttpStatus;

/** Error de una regla de negocio. El manejador global lo convierte en una respuesta Problem Details (RFC 9457). */
public class ErrorNegocio extends RuntimeException {

    public enum Codigo {
        IMPORTE_NO_VALIDO(HttpStatus.UNPROCESSABLE_CONTENT),
        IBAN_NO_VALIDO(HttpStatus.UNPROCESSABLE_CONTENT),
        MISMA_CUENTA(HttpStatus.UNPROCESSABLE_CONTENT),
        SALDO_INSUFICIENTE(HttpStatus.UNPROCESSABLE_CONTENT),
        LIMITE_DIARIO_SUPERADO(HttpStatus.UNPROCESSABLE_CONTENT),
        CUENTA_NO_OPERATIVA(HttpStatus.UNPROCESSABLE_CONTENT),
        CUENTA_NO_ENCONTRADA(HttpStatus.NOT_FOUND),
        CLIENTE_NO_ENCONTRADO(HttpStatus.NOT_FOUND),
        CLAVE_IDEMPOTENCIA_REUTILIZADA(HttpStatus.CONFLICT),
        OPERACION_CONCURRENTE(HttpStatus.CONFLICT),
        CREDENCIALES_INCORRECTAS(HttpStatus.UNAUTHORIZED);

        private final HttpStatus estadoHttp;

        Codigo(HttpStatus estadoHttp) { this.estadoHttp = estadoHttp; }

        public HttpStatus estadoHttp() { return estadoHttp; }
    }

    private final Codigo codigo;

    public ErrorNegocio(Codigo codigo, String mensaje) {
        super(mensaje);
        this.codigo = codigo;
    }

    public Codigo getCodigo() { return codigo; }
}
