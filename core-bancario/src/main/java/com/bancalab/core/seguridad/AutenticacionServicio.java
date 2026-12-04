package com.bancalab.core.seguridad;

import com.bancalab.core.comun.ErrorNegocio;
import com.bancalab.core.comun.ErrorNegocio.Codigo;
import com.bancalab.core.dominio.Cliente;
import com.bancalab.core.repositorio.ClienteRepositorio;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AutenticacionServicio {

    private final ClienteRepositorio clientes;
    private final PasswordEncoder passwordEncoder;
    private final JwtEncoder jwtEncoder;
    private final Clock reloj;
    private final Duration duracionToken;
    /** Hash de una contraseña aleatoria: se compara igualmente cuando el email no existe. */
    private final String hashSenuelo;

    public AutenticacionServicio(ClienteRepositorio clientes, PasswordEncoder passwordEncoder, JwtEncoder jwtEncoder,
                                 Clock reloj, @Value("${banca.jwt.duracion:PT30M}") Duration duracionToken) {
        this.clientes = clientes;
        this.passwordEncoder = passwordEncoder;
        this.jwtEncoder = jwtEncoder;
        this.reloj = reloj;
        this.duracionToken = duracionToken;
        this.hashSenuelo = passwordEncoder.encode(java.util.UUID.randomUUID().toString());
    }

    public record Sesion(String token, Instant expira, Cliente cliente) {}

    @Transactional(readOnly = true)
    public Sesion iniciarSesion(String email, String password) {
        var cliente = clientes.findByEmail(email.strip().toLowerCase()).filter(Cliente::isActivo);
        // Se calcula el hash aunque el usuario no exista, para que el tiempo de respuesta
        // no delate qué emails son clientes del banco (ataque de temporización).
        boolean correcta = passwordEncoder.matches(password, cliente.map(Cliente::getPasswordHash).orElse(hashSenuelo));
        if (cliente.isEmpty() || !correcta) {
            throw new ErrorNegocio(Codigo.CREDENCIALES_INCORRECTAS, "Email o contraseña incorrectos");
        }
        return emitirToken(cliente.get());
    }

    private Sesion emitirToken(Cliente cliente) {
        Instant ahora = reloj.instant();
        Instant expira = ahora.plus(duracionToken);
        var claims = JwtClaimsSet.builder()
                .issuer(ConfiguracionSeguridad.EMISOR)
                .subject(cliente.getEmail())
                .issuedAt(ahora)
                .expiresAt(expira)
                .claim("cid", cliente.getId())
                .claim("nombre", cliente.getNombre())
                .claim("roles", List.of(cliente.getRol().name()))
                .build();
        var cabecera = JwsHeader.with(MacAlgorithm.HS256).build();
        String token = jwtEncoder.encode(JwtEncoderParameters.from(cabecera, claims)).getTokenValue();
        return new Sesion(token, expira, cliente);
    }
}
