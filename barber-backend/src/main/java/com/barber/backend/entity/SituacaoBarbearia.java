package com.barber.backend.entity;

/** Em que pé está a barbearia no SaaS. Só ATIVA aparece no site e consegue usar o painel. */
public enum SituacaoBarbearia {
    /** Cadastrou-se pelo link e espera o super admin aprovar. */
    PENDENTE,
    /** Liberada: site no ar e painel funcionando. */
    ATIVA,
    /** Bloqueada pelo super admin (ex.: não pagou). Site fora do ar e ninguém entra no painel. */
    SUSPENSA
}
