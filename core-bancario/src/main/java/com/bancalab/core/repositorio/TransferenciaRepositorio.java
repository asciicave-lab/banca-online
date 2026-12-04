package com.bancalab.core.repositorio;

import com.bancalab.core.dominio.Transferencia;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface TransferenciaRepositorio extends JpaRepository<Transferencia, Long> {

    @EntityGraph(attributePaths = {"origen", "destino", "origen.titular", "destino.titular"})
    Optional<Transferencia> findByOrdenanteIdAndClaveIdempotencia(Long clienteId, String clave);

    @EntityGraph(attributePaths = {"origen", "destino", "origen.titular", "destino.titular"})
    Page<Transferencia> findByOrdenanteIdOrderByCreadaEnDesc(Long clienteId, Pageable pagina);

    /** Total enviado hoy desde una cuenta, para el límite diario. */
    @Query("""
            select coalesce(sum(t.importe), 0) from Transferencia t
            where t.origen.id = :cuentaId and t.creadaEn >= :desde
            """)
    BigDecimal totalEnviadoDesde(@Param("cuentaId") Long cuentaId, @Param("desde") Instant desde);
}
