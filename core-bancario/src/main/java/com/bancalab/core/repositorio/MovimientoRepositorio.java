package com.bancalab.core.repositorio;

import com.bancalab.core.dominio.Movimiento;
import java.time.Instant;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface MovimientoRepositorio extends JpaRepository<Movimiento, Long> {

    // "left join fetch" trae la transferencia en la misma consulta (evita N+1 y LazyInitializationException).
    // El recuento para la paginación va aparte porque no admite "fetch".
    @Query(value = """
            select m from Movimiento m left join fetch m.transferencia
            where m.cuenta.id = :cuentaId
              and m.creadoEn >= :desde and m.creadoEn < :hasta
              and (:tipo is null or m.tipo = :tipo)
            order by m.creadoEn desc, m.id desc
            """,
            countQuery = """
            select count(m) from Movimiento m
            where m.cuenta.id = :cuentaId
              and m.creadoEn >= :desde and m.creadoEn < :hasta
              and (:tipo is null or m.tipo = :tipo)
            """)
    Page<Movimiento> buscar(@Param("cuentaId") Long cuentaId,
                            @Param("desde") Instant desde,
                            @Param("hasta") Instant hasta,
                            @Param("tipo") Movimiento.Tipo tipo,
                            Pageable pagina);
}
