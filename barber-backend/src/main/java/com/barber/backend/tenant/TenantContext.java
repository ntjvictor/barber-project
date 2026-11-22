package com.barber.backend.tenant;

import java.util.function.Supplier;

/**
 * Guarda "qual barbearia está sendo atendida" durante uma requisição.
 *
 * Quem preenche:
 *  - o JwtAuthFilter, a partir do token de login (rotas logadas);
 *  - os controllers públicos (login, cadastro...), a partir do endereço da barbearia.
 *
 * O Hibernate lê este valor (TenantIdentifierResolver) e filtra TODAS as consultas
 * das entidades marcadas com @TenantId por barbearia_id.
 */
public final class TenantContext {

    /**
     * Valor usado quando nenhuma barbearia foi definida.
     * Não existe barbearia com id 0, então nesse caso nenhuma linha é lida:
     * se alguém esquecer de definir a barbearia, o sistema "falha fechado".
     */
    public static final Long NENHUMA = 0L;

    private static final ThreadLocal<Long> ATUAL = new ThreadLocal<>();

    private TenantContext() {
    }

    public static Long get() {
        Long id = ATUAL.get();
        return id != null ? id : NENHUMA;
    }

    public static void set(Long barbeariaId) {
        ATUAL.set(barbeariaId);
    }

    public static void clear() {
        ATUAL.remove();
    }

    /**
     * Executa a ação "como" a barbearia informada e depois restaura o valor anterior.
     * Importante: chame FORA de uma transação, porque o Hibernate lê a barbearia
     * no momento em que abre a sessão com o banco.
     */
    public static <T> T executarComo(Long barbeariaId, Supplier<T> acao) {
        Long anterior = ATUAL.get();
        ATUAL.set(barbeariaId);
        try {
            return acao.get();
        } finally {
            if (anterior == null) {
                ATUAL.remove();
            } else {
                ATUAL.set(anterior);
            }
        }
    }

    public static void executarComo(Long barbeariaId, Runnable acao) {
        executarComo(barbeariaId, () -> {
            acao.run();
            return null;
        });
    }
}
