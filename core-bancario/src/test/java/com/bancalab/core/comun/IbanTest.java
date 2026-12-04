package com.bancalab.core.comun;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.RepeatedTest;
import org.junit.jupiter.api.Test;

class IbanTest {

    @Test
    void aceptaUnIbanEspanolReal() {
        // IBAN de ejemplo publicado por el Banco de España / CaixaBank
        assertThat(Iban.esValido("ES91 2100 0418 4502 0005 1332")).isTrue();
    }

    @Test
    void rechazaIbanConUnDigitoCambiado() {
        assertThat(Iban.esValido("ES91 2100 0418 4502 0005 1333")).isFalse();
        assertThat(Iban.esValido("ES9121000418")).isFalse();
        assertThat(Iban.esValido("FR7630006000011234567890189")).isFalse();
        assertThat(Iban.esValido(null)).isFalse();
    }

    @RepeatedTest(50)
    void losIbanGeneradosSonValidos() {
        String iban = Iban.generar("0001");
        assertThat(iban).startsWith("ES").hasSize(24).contains("99990001");
        assertThat(Iban.esValido(iban)).isTrue();
    }

    @Test
    void calculaLosDigitosDeControlDelCcc() {
        // CCC 2100 0418 45 0200051332: los dígitos de control son 45
        assertThat(Iban.digitosControlCcc("21000418", "0200051332")).isEqualTo("45");
    }

    @Test
    void formateaEnGruposDeCuatro() {
        assertThat(Iban.formatear("es9121000418450200051332")).isEqualTo("ES91 2100 0418 4502 0005 1332");
    }
}
