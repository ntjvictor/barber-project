package com.barber.backend.pagamento;

/**
 * Como o cliente quer pagar online. Boleto não é oferecido (demora dias para compensar).
 * O Asaas recebe o tipo exato, então a página de pagamento mostra só essa forma.
 */
public enum MeioPagamento {
    PIX("PIX"),
    CARTAO("CREDIT_CARD");

    private final String asaas;

    MeioPagamento(String asaas) {
        this.asaas = asaas;
    }

    /** Nome usado na API do Asaas (billingType). */
    public String asaas() {
        return asaas;
    }

    /** Sem escolha, vai Pix. */
    public static MeioPagamento ouPix(MeioPagamento m) {
        return m == null ? PIX : m;
    }
}
