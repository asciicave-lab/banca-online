package com.bancalab.core.web;

import com.bancalab.core.comun.ErrorNegocio;
import jakarta.validation.ConstraintViolationException;
import java.net.URI;
import java.util.LinkedHashMap;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.PessimisticLockingFailureException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.method.annotation.HandlerMethodValidationException;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;

/**
 * Todos los errores salen en formato Problem Details (RFC 9457), con un "codigo" estable
 * que el frontend puede usar sin depender del texto del mensaje.
 */
@RestControllerAdvice
public class ManejadorErrores extends ResponseEntityExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(ManejadorErrores.class);

    @ExceptionHandler(ErrorNegocio.class)
    ProblemDetail negocio(ErrorNegocio e) {
        return problema(e.getCodigo().estadoHttp(), e.getCodigo().name(), e.getMessage());
    }

    @ExceptionHandler({ObjectOptimisticLockingFailureException.class, PessimisticLockingFailureException.class,
            DataIntegrityViolationException.class})
    ProblemDetail concurrencia(Exception e) {
        log.warn("Conflicto de concurrencia: {}", e.getMessage());
        return problema(HttpStatus.CONFLICT, ErrorNegocio.Codigo.OPERACION_CONCURRENTE.name(),
                "La operación ha coincidido con otra simultánea. Vuelve a intentarlo.");
    }

    @ExceptionHandler(ConstraintViolationException.class)
    ProblemDetail restriccion(ConstraintViolationException e) {
        return problema(HttpStatus.BAD_REQUEST, "DATOS_NO_VALIDOS", e.getMessage());
    }

    @Override
    protected ResponseEntity<Object> handleMethodArgumentNotValid(MethodArgumentNotValidException e, HttpHeaders headers,
                                                                  HttpStatusCode status, WebRequest request) {
        Map<String, String> campos = new LinkedHashMap<>();
        e.getBindingResult().getFieldErrors().forEach(f -> campos.putIfAbsent(f.getField(), f.getDefaultMessage()));
        ProblemDetail p = problema(HttpStatus.BAD_REQUEST, "DATOS_NO_VALIDOS", "Revisa los datos enviados");
        p.setProperty("campos", campos);
        return ResponseEntity.badRequest().body(p);
    }

    @Override
    protected ResponseEntity<Object> handleHandlerMethodValidationException(HandlerMethodValidationException e,
                                                                            HttpHeaders headers, HttpStatusCode status,
                                                                            WebRequest request) {
        return ResponseEntity.badRequest().body(problema(HttpStatus.BAD_REQUEST, "DATOS_NO_VALIDOS",
                "Parámetros no válidos: " + e.getMessage()));
    }

    private static ProblemDetail problema(HttpStatusCode estado, String codigo, String detalle) {
        ProblemDetail p = ProblemDetail.forStatusAndDetail(estado, detalle);
        p.setType(URI.create("https://bancalab.dev/errores/" + codigo.toLowerCase().replace('_', '-')));
        p.setTitle(codigo);
        p.setProperty("codigo", codigo);
        return p;
    }
}
