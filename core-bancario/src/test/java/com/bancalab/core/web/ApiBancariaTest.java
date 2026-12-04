package com.bancalab.core.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.bancalab.core.Escenario;
import com.bancalab.core.dominio.Cliente;
import com.bancalab.core.dominio.Cuenta;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

/** Pruebas de la API completa: HTTP → seguridad → servicio → base de datos (H2). */
@SpringBootTest
@ActiveProfiles("test")
class ApiBancariaTest {

    @Autowired WebApplicationContext contexto;
    @Autowired Escenario escenario;

    MockMvc mvc;
    Cliente ana;
    Cliente luis;
    Cuenta cuentaAna;
    Cuenta cuentaLuis;
    String tokenAna;

    @BeforeEach
    void preparar() {
        mvc = MockMvcBuilders.webAppContextSetup(contexto).apply(SecurityMockMvcConfigurers.springSecurity()).build();
        ana = escenario.cliente();
        luis = escenario.cliente();
        cuentaAna = escenario.cuenta(ana, "1000.00", "500");
        cuentaLuis = escenario.cuenta(luis, "50.00");
        tokenAna = escenario.token(ana);
    }

    private ResultActions transferir(String token, String clave, String origen, String destino, String importe)
            throws Exception {
        var peticion = post("/api/v1/transferencias")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"ibanOrigen":"%s","ibanDestino":"%s","importe":%s,"concepto":"Prueba"}
                        """.formatted(origen, destino, importe));
        if (token != null) peticion.header("Authorization", token);
        if (clave != null) peticion.header("Idempotency-Key", clave);
        return mvc.perform(peticion);
    }

    private ResultActions transferir(String origen, String destino, String importe) throws Exception {
        return transferir(tokenAna, UUID.randomUUID().toString(), origen, destino, importe);
    }

    // ---------- Autenticación ----------

    @Test
    void loginCorrectoDevuelveToken() throws Exception {
        mvc.perform(post("/api/v1/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"%s\",\"password\":\"%s\"}".formatted(ana.getEmail(), Escenario.PASSWORD)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.tokenType").value("Bearer"))
                .andExpect(jsonPath("$.cliente.rol").value("CLIENTE"));
    }

    @Test
    void loginIncorrectoDevuelve401ConCodigo() throws Exception {
        mvc.perform(post("/api/v1/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"%s\",\"password\":\"mala\"}".formatted(ana.getEmail())))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.codigo").value("CREDENCIALES_INCORRECTAS"));
    }

    @Test
    void sinTokenNoSePuedeEntrar() throws Exception {
        mvc.perform(get("/api/v1/posicion-global")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/v1/posicion-global").header("Authorization", "Bearer token.falso.x"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void unClienteNoEntraEnLaZonaDeGestor() throws Exception {
        mvc.perform(get("/api/v1/gestor/clientes").header("Authorization", tokenAna)).andExpect(status().isForbidden());
    }

    // ---------- Consultas ----------

    @Test
    void posicionGlobalSumaLasCuentas() throws Exception {
        escenario.cuenta(ana, "250.50");
        mvc.perform(get("/api/v1/posicion-global").header("Authorization", tokenAna))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.saldoTotal").value(1250.50))
                .andExpect(jsonPath("$.cuentas", hasSize(2)));
    }

    @Test
    void noSeVenCuentasAjenas() throws Exception {
        mvc.perform(get("/api/v1/cuentas/" + cuentaLuis.getIban()).header("Authorization", tokenAna))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.codigo").value("CUENTA_NO_ENCONTRADA"));
    }

    // ---------- Transferencias ----------

    @Test
    void transferenciaCorrectaMueveElDineroYGeneraMovimientos() throws Exception {
        transferir(cuentaAna.getIban(), cuentaLuis.getIban(), "100.25")
                .andExpect(status().isCreated())
                .andExpect(header().exists("Location"))
                .andExpect(jsonPath("$.estado").value("COMPLETADA"))
                .andExpect(jsonPath("$.beneficiario").value(luis.getNombre()));

        assertThat(escenario.saldo(cuentaAna.getIban())).isEqualByComparingTo("899.75");
        assertThat(escenario.saldo(cuentaLuis.getIban())).isEqualByComparingTo("150.25");

        mvc.perform(get("/api/v1/cuentas/" + cuentaAna.getIban() + "/movimientos").header("Authorization", tokenAna))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.total").value(2))
                .andExpect(jsonPath("$.elementos[0].tipo").value("TRANSFERENCIA_EMITIDA"))
                .andExpect(jsonPath("$.elementos[0].importe").value(-100.25))
                .andExpect(jsonPath("$.elementos[0].saldoResultante").value(899.75));

        mvc.perform(get("/api/v1/cuentas/" + cuentaAna.getIban() + "/movimientos?tipo=INGRESO")
                        .header("Authorization", tokenAna))
                .andExpect(jsonPath("$.total").value(1));
    }

    @Test
    void repetirConLaMismaClaveNoCobraDosVeces() throws Exception {
        String clave = UUID.randomUUID().toString();
        String referencia = com.jayway.jsonpath.JsonPath.read(
                transferir(tokenAna, clave, cuentaAna.getIban(), cuentaLuis.getIban(), "10.00")
                        .andExpect(status().isCreated())
                        .andReturn().getResponse().getContentAsString(), "$.referencia");

        transferir(tokenAna, clave, cuentaAna.getIban(), cuentaLuis.getIban(), "10.00")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.referencia").value(referencia));

        assertThat(escenario.saldo(cuentaAna.getIban())).isEqualByComparingTo("990.00");

        // Misma clave para otra transferencia distinta: se rechaza
        transferir(tokenAna, clave, cuentaAna.getIban(), cuentaLuis.getIban(), "99.00")
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.codigo").value("CLAVE_IDEMPOTENCIA_REUTILIZADA"));
    }

    @Test
    void saldoInsuficiente() throws Exception {
        Cuenta pobre = escenario.cuenta(ana, "5.00");
        transferir(pobre.getIban(), cuentaLuis.getIban(), "5.01")
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.codigo").value("SALDO_INSUFICIENTE"));
        assertThat(escenario.saldo(pobre.getIban())).isEqualByComparingTo("5.00");
    }

    @Test
    void limiteDiario() throws Exception {
        transferir(cuentaAna.getIban(), cuentaLuis.getIban(), "400").andExpect(status().isCreated());
        transferir(cuentaAna.getIban(), cuentaLuis.getIban(), "100.01")
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.codigo").value("LIMITE_DIARIO_SUPERADO"));
        transferir(cuentaAna.getIban(), cuentaLuis.getIban(), "100").andExpect(status().isCreated());
    }

    @Test
    void reglasDeValidacion() throws Exception {
        transferir(cuentaAna.getIban(), cuentaAna.getIban(), "1")
                .andExpect(jsonPath("$.codigo").value("MISMA_CUENTA"));
        transferir(cuentaAna.getIban(), "ES0012345678901234567890", "1")
                .andExpect(jsonPath("$.codigo").value("IBAN_NO_VALIDO"));
        transferir(cuentaAna.getIban(), "ES9121000418450200051332", "1") // válido pero de otro banco
                .andExpect(status().isNotFound());
        transferir(cuentaLuis.getIban(), cuentaAna.getIban(), "1") // origen ajeno
                .andExpect(status().isNotFound());
        transferir(cuentaAna.getIban(), cuentaLuis.getIban(), "1.001")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.codigo").value("DATOS_NO_VALIDOS"));
        transferir(tokenAna, null, cuentaAna.getIban(), cuentaLuis.getIban(), "1")
                .andExpect(status().isBadRequest());
        transferir(null, "clave-sin-token", cuentaAna.getIban(), cuentaLuis.getIban(), "1")
                .andExpect(status().isUnauthorized());

        assertThat(escenario.saldo(cuentaAna.getIban())).isEqualByComparingTo("1000.00");
    }

    // ---------- Gestor ----------

    @Test
    void elGestorBloqueaUnaCuentaYEstaDejaDeOperar() throws Exception {
        String tokenGestor = escenario.token(escenario.cliente(Cliente.Rol.GESTOR));

        mvc.perform(put("/api/v1/gestor/cuentas/" + cuentaLuis.getIban() + "/bloqueo")
                        .header("Authorization", tokenGestor)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"bloqueada\":true}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.estado").value("BLOQUEADA"));

        transferir(cuentaAna.getIban(), cuentaLuis.getIban(), "10")
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.codigo").value("CUENTA_NO_OPERATIVA"));
        // Al fallar, la transacción se deshace entera: a Ana no se le ha cobrado nada
        assertThat(escenario.saldo(cuentaAna.getIban())).isEqualByComparingTo("1000.00");

        mvc.perform(post("/api/v1/gestor/cuentas/" + cuentaAna.getIban() + "/ingresos")
                        .header("Authorization", tokenGestor)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"importe\":25.50}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.saldo").value(1025.50));
    }
}
