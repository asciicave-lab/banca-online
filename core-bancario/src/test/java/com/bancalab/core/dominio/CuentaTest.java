package com.bancalab.core.dominio;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.bancalab.core.comun.ErrorNegocio;
import java.math.BigDecimal;
import org.junit.jupiter.api.Test;

/** Reglas del dominio, sin Spring ni base de datos: se ejecutan en milisegundos. */
class CuentaTest {

    private final Cliente titular = new Cliente("12345678Z", "Ana", "ana@test.dev", "x", Cliente.Rol.CLIENTE);

    private Cuenta cuentaCon(String saldo) {
        Cuenta cuenta = new Cuenta("ES9121000418450200051332", titular, "Nómina", new BigDecimal("1000"));
        cuenta.ingresar(new BigDecimal(saldo));
        return cuenta;
    }

    @Test
    void ingresaYRetiraConPrecisionDeCentimos() {
        Cuenta cuenta = cuentaCon("100.10");
        cuenta.retirar(new BigDecimal("0.20"));
        assertThat(cuenta.getSaldo()).isEqualByComparingTo("99.90");
        assertThat(cuenta.getSaldo().scale()).isEqualTo(2);
    }

    @Test
    void noPermiteQuedarseEnNegativo() {
        Cuenta cuenta = cuentaCon("50");
        assertThatThrownBy(() -> cuenta.retirar(new BigDecimal("50.01")))
                .isInstanceOf(ErrorNegocio.class)
                .extracting("codigo").isEqualTo(ErrorNegocio.Codigo.SALDO_INSUFICIENTE);
        assertThat(cuenta.getSaldo()).isEqualByComparingTo("50");
    }

    @Test
    void unaCuentaBloqueadaNoOpera() {
        Cuenta cuenta = cuentaCon("50");
        cuenta.bloquear();
        assertThatThrownBy(() -> cuenta.retirar(BigDecimal.ONE))
                .extracting("codigo").isEqualTo(ErrorNegocio.Codigo.CUENTA_NO_OPERATIVA);
        assertThatThrownBy(() -> cuenta.ingresar(BigDecimal.ONE))
                .extracting("codigo").isEqualTo(ErrorNegocio.Codigo.CUENTA_NO_OPERATIVA);
        cuenta.desbloquear();
        cuenta.retirar(BigDecimal.ONE);
        assertThat(cuenta.getSaldo()).isEqualByComparingTo("49");
    }

    @Test
    void rechazaImportesCeroNegativosOConMasDeDosDecimales() {
        Cuenta cuenta = cuentaCon("50");
        for (String malo : new String[] {"0", "-5", "1.001"}) {
            assertThatThrownBy(() -> cuenta.ingresar(new BigDecimal(malo)))
                    .extracting("codigo").isEqualTo(ErrorNegocio.Codigo.IMPORTE_NO_VALIDO);
        }
    }
}
