package com.barber.backend.repository;

import com.barber.backend.entity.RecebimentoPlano;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDate;
import java.util.List;

public interface RecebimentoPlanoRepository extends JpaRepository<RecebimentoPlano, Long> {

    boolean existsByCobrancaId(String cobrancaId);

    /** Última mensalidade recebida de uma assinatura (para reembolsar). */
    java.util.Optional<RecebimentoPlano> findFirstByAssinaturaIdAndValorGreaterThanOrderByIdDesc(
            Long assinaturaId, java.math.BigDecimal valor);

    List<RecebimentoPlano> findByDataGreaterThanEqualAndDataLessThan(LocalDate de, LocalDate ate);
}
