package com.barber.backend.entity;

import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.ColumnDefault;
import org.hibernate.annotations.CreationTimestamp;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

/**
 * Uma barbearia cliente do SaaS.
 * Esta é a única tabela SEM barbearia_id: ela é a própria "dona" dos dados.
 */
@Entity
@Table(name = "barbearias")
@Getter
@Setter
@NoArgsConstructor
public class Barbearia {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 120)
    private String nome;

    /** Endereço da barbearia no site, ex.: "barberclube" -> seusite.com/barberclube */
    @Column(nullable = false, unique = true, length = 40)
    private String slug;

    /** Espelho de "situacao == ATIVA" (muitas consultas antigas usam este campo). Mude só por setSituacao. */
    @Column(nullable = false)
    @Setter(AccessLevel.NONE)
    private boolean ativa = true;

    /** Pendente (esperando aprovação), ativa ou suspensa. Ver SituacaoBarbearia. */
    @Enumerated(EnumType.STRING)
    @ColumnDefault("'ATIVA'")
    @Column(nullable = false, length = 20)
    @Setter(AccessLevel.NONE)
    private SituacaoBarbearia situacao = SituacaoBarbearia.ATIVA;

    /** Quando a situação mudou pela última vez (aprovação, suspensão...). */
    private Instant situacaoAlteradaEm;

    /**
     * Domínio próprio da barbearia, ex.: "bardoze.com" (sem https://, sem www, sem barra).
     * Vazio = o site abre só no endereço da plataforma (seusite.com/slug).
     */
    @Column(unique = true, length = 253)
    private String dominio;

    /** Domínio que a barbearia pediu no cadastro (só sugestão; quem compra e define é o super admin). */
    @Column(length = 253)
    private String dominioDesejado;

    /** Plano que a barbearia paga pelo SaaS. Vazio = você ainda não definiu. */
    @Enumerated(EnumType.STRING)
    @Column(length = 20)
    private PlanoSaas planoSaas;

    public void setSituacao(SituacaoBarbearia situacao) {
        this.situacao = situacao;
        this.ativa = situacao == SituacaoBarbearia.ATIVA;
        this.situacaoAlteradaEm = Instant.now();
        if (situacao == SituacaoBarbearia.ATIVA) {
            this.exclusaoAgendadaPara = null; // reativou: desiste da exclusão
        }
    }

    // ---------- Dados mostrados na Home (editáveis no painel do dono) ----------

    @Column(columnDefinition = "TEXT")
    private String sobre;

    /** Frase curta de apresentação, mostrada no topo da Home ao lado da logo. */
    @Column(length = 240)
    private String apresentacao;

    @Column(length = 200)
    private String endereco;

    /** Só números, com DDD. Ex.: 31999990000 */
    @Column(length = 20)
    private String whatsapp;

    @Column(length = 20)
    private String telefone;

    /** Sem o @. Ex.: barberclube */
    @Column(length = 60)
    private String instagram;

    @Column(length = 160)
    private String email;

    /** Caminho do arquivo enviado. Ex.: /uploads/1/abc.jpg */
    @Column(length = 300)
    private String logoUrl;

    /** Fundo do topo da Home (o site deixa em P&B com a cor da paleta por cima). Vazio = cor sólida da paleta. */
    @Column(length = 300)
    private String imagemTopoUrl;

    /** Fundo do lado escuro da tela de login. Vazio = cor sólida da paleta. */
    @Column(length = 300)
    private String imagemLoginUrl;

    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "barbearia_fotos", joinColumns = @JoinColumn(name = "barbearia_id"))
    @OrderColumn(name = "posicao")
    @Column(name = "url", length = 300, nullable = false)
    private List<String> fotos = new ArrayList<>();

    /** Até quantos minutos antes do horário o cliente pode cancelar/reagendar. */
    @ColumnDefault("120")
    @Column(nullable = false)
    private int prazoCancelamentoMinutos = 120;

    /** De quantos em quantos minutos a agenda oferece horários (ex.: 30 -> 09:00, 09:30...). */
    @ColumnDefault("30")
    @Column(nullable = false)
    private int intervaloAgendaMinutos = 30;

    /** Regra para cancelamento de corte já pago. */
    @Enumerated(EnumType.STRING)
    @ColumnDefault("'CLIENTE_ESCOLHE'")
    @Column(nullable = false, length = 20)
    private PoliticaCancelamentoPago politicaCancelamentoPago = PoliticaCancelamentoPago.CLIENTE_ESCOLHE;

    /**
     * Exclusão agendada pelo super admin (só barbearias com domínio próprio esperam 7 dias).
     * Vazio = nada agendado. Reativar a barbearia cancela.
     */
    private Instant exclusaoAgendadaPara;

    /** Paleta de cores do site (ver PaletaCores). */
    @Enumerated(EnumType.STRING)
    @ColumnDefault("'CLASSICO'")
    @Column(nullable = false, length = 20)
    private PaletaCores paleta = PaletaCores.CLASSICO;

    /** O cliente pode pagar pelo site (Pix/cartão via Asaas)? */
    @ColumnDefault("false")
    @Column(nullable = false)
    private boolean aceitaPagamentoOnline = false;

    @CreationTimestamp
    @Column(nullable = false, updatable = false)
    private Instant criadaEm;

    public Barbearia(String nome, String slug) {
        this.nome = nome;
        this.slug = slug;
    }

    // ---------- Conta Asaas da própria barbearia (o dinheiro cai direto nela) ----------

    /** Chave de API do Asaas da barbearia, CIFRADA (ver Cripto). Nunca sai da API. */
    @Column(length = 600)
    private String asaasChaveCifrada;

    /** Nome do titular da conta Asaas conectada (só para mostrar no painel). */
    @Column(length = 160)
    private String asaasContaNome;

    @Column(length = 160)
    private String asaasContaEmail;

    /** Webhook cadastrado na conta Asaas da barbearia (para poder apagar ao desconectar). */
    @Column(length = 80)
    private String asaasWebhookId;

    /** Hash do token que o Asaas manda no aviso de pagamento desta barbearia. */
    @Column(length = 64)
    private String asaasWebhookTokenHash;

    private java.time.Instant asaasConectadoEm;

    /** O site pode virar app instalável? Só barbearia ativa no plano que inclui o app (o super admin escolhe). */
    public boolean isAppLiberado() {
        return isAtiva() && planoSaas != null && planoSaas.isIncluiApp();
    }

    public boolean isAsaasConectado() {
        return asaasChaveCifrada != null;
    }
}
