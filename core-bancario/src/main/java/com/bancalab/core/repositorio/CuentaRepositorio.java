package com.bancalab.core.repositorio;

import com.bancalab.core.dominio.Cuenta;
import jakarta.persistence.LockModeType;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface CuentaRepositorio extends JpaRepository<Cuenta, Long> {

    List<Cuenta> findByTitularIdOrderByCreadaEnAsc(Long clienteId);

    @EntityGraph(attributePaths = "titular")
    Optional<Cuenta> findByIban(String iban);

    boolean existsByIban(String iban);

    /**
     * Bloquea las filas (SELECT … FOR UPDATE) hasta que termine la transacción.
     * Siempre en el mismo orden (por id) para que dos transferencias cruzadas
     * A→B y B→A no se queden esperándose la una a la otra (interbloqueo).
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select c from Cuenta c join fetch c.titular where c.iban in :ibans order by c.id")
    List<Cuenta> bloquearPorIban(@Param("ibans") Collection<String> ibans);
}
