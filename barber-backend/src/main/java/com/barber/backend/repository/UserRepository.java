package com.barber.backend.repository;

import com.barber.backend.entity.Papel;
import com.barber.backend.entity.User;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

/**
 * Todas as consultas daqui já vêm filtradas pela barbearia atual (@TenantId).
 * Não é preciso (nem se deve) passar barbeariaId nos métodos.
 */
public interface UserRepository extends JpaRepository<User, Long> {

    Optional<User> findByEmail(String email);

    Optional<User> findByCpf(String cpf);

    boolean existsByEmail(String email);

    boolean existsByCpf(String cpf);

    List<User> findByPapelOrderByNameAsc(Papel papel);
}
