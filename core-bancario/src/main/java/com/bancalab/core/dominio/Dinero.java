package com.bancalab.core.dominio;

import com.bancalab.core.comun.ErrorNegocio;
import java.math.BigDecimal;
import java.math.RoundingMode;

/** Reglas para importes: siempre BigDecimal con 2 decimales (nunca double para dinero). */
public final class Dinero {

    private Dinero() {}

    public static BigDecimal cero() {
        return BigDecimal.ZERO.setScale(2);
    }

    /** Normaliza a 2 decimales; rechaza importes con más decimales en vez de redondear en silencio. */
    public static BigDecimal normalizar(BigDecimal importe) {
        if (importe == null) {
            throw new ErrorNegocio(ErrorNegocio.Codigo.IMPORTE_NO_VALIDO, "El importe es obligatorio");
        }
        try {
            return importe.setScale(2, RoundingMode.UNNECESSARY);
        } catch (ArithmeticException e) {
            throw new ErrorNegocio(ErrorNegocio.Codigo.IMPORTE_NO_VALIDO, "El importe no puede tener más de 2 decimales");
        }
    }

    public static BigDecimal positivo(BigDecimal importe) {
        BigDecimal normalizado = normalizar(importe);
        if (normalizado.signum() <= 0) {
            throw new ErrorNegocio(ErrorNegocio.Codigo.IMPORTE_NO_VALIDO, "El importe debe ser mayor que cero");
        }
        return normalizado;
    }
}
