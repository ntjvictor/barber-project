package com.barber.backend.controller;

import com.barber.backend.dto.ClienteResponse;
import com.barber.backend.entity.Papel;
import com.barber.backend.repository.UserRepository;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * Clientes da barbearia de quem está logado.
 * Não recebe barbeariaId: o filtro já vem do token (@TenantId).
 */
@RestController
@RequestMapping("/api/clientes")
public class ClienteController {

    private final UserRepository userRepository;

    public ClienteController(UserRepository userRepository) {
        this.userRepository = userRepository;
    }

    @GetMapping
    @PreAuthorize("hasAnyRole('DONO', 'BARBEIRO')")
    public List<ClienteResponse> listar() {
        return userRepository.findByPapelOrderByNameAsc(Papel.CLIENTE).stream()
                .map(ClienteResponse::de)
                .toList();
    }
}
