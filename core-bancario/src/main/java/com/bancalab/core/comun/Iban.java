package com.bancalab.core.comun;

import java.math.BigInteger;
import java.util.Locale;
import java.util.concurrent.ThreadLocalRandom;

/**
 * Validación y generación de IBAN españoles con dígitos de control reales (norma ISO 13616, módulo 97).
 * Entidad ficticia 9999 ("BancaLab") para que nunca coincida con un banco real.
 */
public final class Iban {

    private static final String ENTIDAD = "9999";
    private static final BigInteger NOVENTA_Y_SIETE = BigInteger.valueOf(97);

    private Iban() {}

    /** Quita espacios y pasa a mayúsculas: "es91 2100..." → "ES912100..." */
    public static String normalizar(String iban) {
        return iban == null ? "" : iban.replaceAll("\\s+", "").toUpperCase(Locale.ROOT);
    }

    public static boolean esValido(String iban) {
        String limpio = normalizar(iban);
        if (!limpio.matches("ES\\d{22}")) {
            return false;
        }
        return mod97(limpio.substring(4) + limpio.substring(0, 4)) == 1;
    }

    public static String generar(String oficina) {
        ThreadLocalRandom aleatorio = ThreadLocalRandom.current();
        String numeroCuenta = String.format("%010d", aleatorio.nextLong(1_000_000_000L, 10_000_000_000L));
        String ccc = ENTIDAD + oficina + digitosControlCcc(ENTIDAD + oficina, numeroCuenta) + numeroCuenta;
        int control = 98 - mod97(ccc + "ES00");
        return "ES" + String.format("%02d", control) + ccc;
    }

    /** Dígitos de control del CCC español (los dos números entre la oficina y la cuenta). */
    static String digitosControlCcc(String entidadOficina, String cuenta) {
        int[] pesos = {1, 2, 4, 8, 5, 10, 9, 7, 3, 6};
        return "" + digito("00" + entidadOficina, pesos) + digito(cuenta, pesos);
    }

    private static int digito(String diezCifras, int[] pesos) {
        int suma = 0;
        for (int i = 0; i < 10; i++) {
            suma += Character.getNumericValue(diezCifras.charAt(i)) * pesos[i];
        }
        int resultado = 11 - (suma % 11);
        return resultado == 11 ? 0 : resultado == 10 ? 1 : resultado;
    }

    /** Convierte letras a números (A=10 … Z=35) y calcula el resto entre 97. */
    private static int mod97(String texto) {
        StringBuilder numerico = new StringBuilder();
        for (char c : texto.toCharArray()) {
            numerico.append(Character.isLetter(c) ? String.valueOf(c - 'A' + 10) : String.valueOf(c));
        }
        return new BigInteger(numerico.toString()).mod(NOVENTA_Y_SIETE).intValue();
    }

    /** "ES9121000418450200051332" → "ES91 2100 0418 4502 0005 1332" */
    public static String formatear(String iban) {
        return normalizar(iban).replaceAll("(.{4})(?!$)", "$1 ");
    }
}
