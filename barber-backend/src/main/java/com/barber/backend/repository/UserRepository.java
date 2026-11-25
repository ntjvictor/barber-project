package com.barber.backend.repository;

import com.barber.backend.entity.Papel;
import com.barber.backend.entity.User;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

/**
 * Todas as consultas daqui já vêm filtradas pela barbearia atual (@TenantId).
 * Não é preciso (nem se deve) passar barbeariaId nos métodos.
 */
public interface UserRepository extends JpaRepository<User, Long> {

    Optional<User> findByEmail(String email);

    /** Situação da conta para conferir cada requisição (bem leve: só 3 colunas). */
    @org.springframework.data.jpa.repository.Query(
            "select new com.barber.backend.repository.UserRepository$SituacaoSessao(u.ativo, u.bloqueadoEm, u.sessoesValidasDesde) "
                    + "from User u where u.id = :id")
    Optional<SituacaoSessao> situacaoSessao(@org.springframework.data.repository.query.Param("id") Long id);

    record SituacaoSessao(boolean ativo, java.time.Instant bloqueadoEm, java.time.Instant sessoesValidasDesde) {
    }

    Optional<User> findByCpf(String cpf);

    boolean existsByEmail(String email);

    boolean existsByCpf(String cpf);

    List<User> findByPapelOrderByNameAsc(Papel papel);

    List<User> findByPapelAndRemovidoFalseOrderByNameAsc(Papel papel);

    List<User> findByPapelAndAtivoTrueOrderByNameAsc(Papel papel);

    long countByPapel(Papel papel);

    /** Dono (só um por barbearia). */
    java.util.Optional<User> findFirstByPapel(Papel papel);

    /**
     * Trava a linha do barbeiro até o fim da transação.
     * Duas pessoas agendando com o mesmo barbeiro ao mesmo tempo ficam "na fila":
     * a segunda só confere os horários depois que a primeira terminou de salvar.
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select u from User u where u.id = :id")
    java.util.Optional<User> travarPorId(@Param("id") Long id);

    long countByPapelAndAtivoTrue(Papel papel);
}
