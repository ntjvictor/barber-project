package com.barber.backend.service;

import jakarta.mail.internet.MimeMessage;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.MailException;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.stereotype.Service;
import org.springframework.web.util.HtmlUtils;

/**
 * Envio de e-mail por SMTP (Brevo, Resend, Gmail...). Hoje usado só no "esqueci a senha".
 * Avisos de agendamento vão pelo botão de WhatsApp do painel (grátis).
 *
 * Sem SMTP configurado, nada é enviado: o link aparece no log (bom para desenvolver).
 */
@Service
public class EmailService {

    private static final Logger log = LoggerFactory.getLogger(EmailService.class);

    private final ObjectProvider<JavaMailSender> mailSender;
    private final String host;
    private final String remetente;

    public EmailService(ObjectProvider<JavaMailSender> mailSender,
                        @Value("${spring.mail.host:}") String host,
                        @Value("${app.mail.from:}") String remetente) {
        this.mailSender = mailSender;
        this.host = host == null ? "" : host.trim();
        this.remetente = remetente == null ? "" : remetente.trim();
    }

    public boolean configurado() {
        return !host.isEmpty() && !remetente.isEmpty() && mailSender.getIfAvailable() != null;
    }

    /** E-mail de "criar nova senha". Devolve true se foi enviado. */
    public boolean enviarRecuperacaoSenha(String para, String nomePessoa, String nomeBarbearia, String link, long minutos) {
        if (!configurado()) {
            log.warn("[E-MAIL NÃO CONFIGURADO] Link de nova senha para {}: {}", para, link);
            return false;
        }
        String primeiroNome = nomePessoa == null ? "" : nomePessoa.trim().split("\\s+")[0];
        String assunto = nomeBarbearia + " · Criar nova senha";
        String texto = """
                Olá, %s!

                Recebemos um pedido para criar uma nova senha na %s.
                Para continuar, abra o link abaixo (ele vale por %d minutos e só pode ser usado uma vez):

                %s

                Se não foi você, é só ignorar este e-mail: sua senha continua a mesma.
                """.formatted(primeiroNome, nomeBarbearia, minutos, link);
        String html = """
                <div style="font-family:Arial,Helvetica,sans-serif;max-width:520px;margin:0 auto;padding:32px;color:#0b0b0b">
                  <p style="font-family:Georgia,serif;font-size:22px;margin:0 0 24px">%s</p>
                  <p style="font-size:15px;line-height:1.6">Olá, %s!</p>
                  <p style="font-size:15px;line-height:1.6">Recebemos um pedido para criar uma nova senha. O link vale por %d minutos e só pode ser usado uma vez.</p>
                  <p style="margin:32px 0">
                    <a href="%s" style="background:#0b0b0b;color:#ffffff;padding:14px 28px;text-decoration:none;font-size:13px;letter-spacing:2px;text-transform:uppercase">Criar nova senha</a>
                  </p>
                  <p style="font-size:13px;line-height:1.6;color:#505050">Se não foi você, é só ignorar este e-mail: sua senha continua a mesma.</p>
                </div>
                """.formatted(HtmlUtils.htmlEscape(nomeBarbearia), HtmlUtils.htmlEscape(primeiroNome), minutos,
                HtmlUtils.htmlEscape(link));
        return enviar(para, assunto, texto, html, nomeBarbearia);
    }

    /**
     * Aviso de conta bloqueada por muitas senhas erradas.
     * Com link: botão para criar senha nova. Sem link (barbeiro): pede para falar com o dono.
     */
    public boolean enviarAlertaBloqueio(String para, String nomePessoa, String nomeBarbearia, String link, long minutos) {
        if (!configurado()) {
            log.warn("[E-MAIL NÃO CONFIGURADO] Conta de {} bloqueada por senhas erradas. Link: {}", para, link);
            return false;
        }
        String primeiroNome = nomePessoa == null ? "" : nomePessoa.trim().split("\\s+")[0];
        String assunto = nomeBarbearia + " · Sua conta está com suspeita de invasão";
        String acaoTexto = link != null
                ? "Para liberar sua conta, troque sua senha neste link (vale por %d minutos):\n\n%s\n\nSe o link vencer, use \"Esqueci minha senha\" na tela de login.".formatted(minutos, link)
                : "Para liberar sua conta, peça ao dono da barbearia para definir uma senha nova para você.";
        String texto = """
                Olá, %s!

                Alguém errou a senha da sua conta na %s %d vezes seguidas.
                Por segurança, sua conta foi BLOQUEADA: ninguém consegue entrar nela até a senha ser trocada.

                %s

                Se foi você que errou, é só trocar a senha. Se não foi, troque mesmo assim: alguém pode estar tentando invadir sua conta.
                """.formatted(primeiroNome, nomeBarbearia, AuthService.MAX_TENTATIVAS, acaoTexto);
        String acaoHtml = link != null
                ? """
                  <p style="font-size:15px;line-height:1.6">Para liberar sua conta, troque sua senha. O link vale por %d minutos.</p>
                  <p style="margin:32px 0">
                    <a href="%s" style="background:#0b0b0b;color:#ffffff;padding:14px 28px;text-decoration:none;font-size:13px;letter-spacing:2px;text-transform:uppercase">Trocar minha senha</a>
                  </p>
                  <p style="font-size:13px;line-height:1.6;color:#505050">Se o link vencer, use "Esqueci minha senha" na tela de login.</p>
                  """.formatted(minutos, HtmlUtils.htmlEscape(link))
                : """
                  <p style="font-size:15px;line-height:1.6">Para liberar sua conta, peça ao dono da barbearia para definir uma senha nova para você.</p>
                  """;
        String html = """
                <div style="font-family:Arial,Helvetica,sans-serif;max-width:520px;margin:0 auto;padding:32px;color:#0b0b0b">
                  <p style="font-family:Georgia,serif;font-size:22px;margin:0 0 24px">%s</p>
                  <p style="font-size:15px;line-height:1.6">Olá, %s!</p>
                  <p style="font-size:15px;line-height:1.6"><strong>Sua conta está com suspeita de invasão.</strong> Alguém errou a senha %d vezes seguidas e, por segurança, a conta foi bloqueada até a senha ser trocada.</p>
                  %s
                  <p style="font-size:13px;line-height:1.6;color:#505050">Se foi você que errou, é só trocar a senha. Se não foi, troque mesmo assim.</p>
                </div>
                """.formatted(HtmlUtils.htmlEscape(nomeBarbearia), HtmlUtils.htmlEscape(primeiroNome),
                AuthService.MAX_TENTATIVAS, acaoHtml);
        return enviar(para, assunto, texto, html, nomeBarbearia);
    }

    /** Alerta: a conta que recebe os pagamentos online foi conectada, trocada ou desconectada. */
    public boolean enviarAlertaContaPagamento(String para, String nomePessoa, String nomeBarbearia,
                                              String acao, String titular, String quemFez) {
        String acaoTexto = switch (acao) {
            case "TROCADA" -> "foi TROCADA";
            case "DESCONECTADA" -> "foi DESCONECTADA";
            default -> "foi conectada";
        };
        if (!configurado()) {
            log.warn("[E-MAIL NÃO CONFIGURADO] Alerta para {}: conta de recebimento {} (titular {}, por {})",
                    para, acaoTexto, titular, quemFez);
            return false;
        }
        String primeiroNome = nomePessoa == null ? "" : nomePessoa.trim().split("\\s+")[0];
        String titularTxt = titular == null || titular.isBlank() ? "(sem nome)" : titular;
        String assunto = nomeBarbearia + " · Alerta: conta de recebimento " + acaoTexto.replace("foi ", "").toLowerCase();
        String texto = """
                Olá, %s!

                A conta Asaas que recebe os pagamentos online da %s %s.
                Titular da conta: %s
                Feito por: %s

                Se foi você, está tudo certo.
                Se NÃO foi você: troque sua senha agora ("Esqueci minha senha" na tela de login),
                entre no painel e confira em Barbearia > Pagamentos.
                """.formatted(primeiroNome, nomeBarbearia, acaoTexto, titularTxt, quemFez);
        String html = """
                <div style="font-family:Arial,Helvetica,sans-serif;max-width:520px;margin:0 auto;padding:32px;color:#0b0b0b">
                  <p style="font-family:Georgia,serif;font-size:22px;margin:0 0 24px">%s</p>
                  <p style="font-size:15px;line-height:1.6">Olá, %s!</p>
                  <p style="font-size:15px;line-height:1.6"><strong>A conta Asaas que recebe os pagamentos online %s.</strong></p>
                  <p style="font-size:15px;line-height:1.6">Titular da conta: <strong>%s</strong><br>Feito por: %s</p>
                  <p style="font-size:15px;line-height:1.6">Se foi você, está tudo certo.</p>
                  <p style="font-size:15px;line-height:1.6;color:#b00020"><strong>Se NÃO foi você:</strong> troque sua senha agora ("Esqueci minha senha" na tela de login) e confira em Painel &gt; Barbearia &gt; Pagamentos.</p>
                </div>
                """.formatted(HtmlUtils.htmlEscape(nomeBarbearia), HtmlUtils.htmlEscape(primeiroNome), acaoTexto,
                HtmlUtils.htmlEscape(titularTxt), HtmlUtils.htmlEscape(quemFez));
        return enviar(para, assunto, texto, html, nomeBarbearia);
    }

    /** Alerta para o super admin: senhas erradas seguidas no login da área de administração. */
    public boolean enviarAlertaSuperAdmin(String para, long minutos) {
        if (!configurado()) {
            log.warn("[E-MAIL NÃO CONFIGURADO] Super admin {} bloqueado por {} min ({} senhas erradas)", para, minutos, AuthService.MAX_TENTATIVAS_SUPER_ADMIN);
            return false;
        }
        String assunto = "Alerta de segurança · acesso de administrador bloqueado";
        String texto = """
                Alguém errou a senha do super admin %d vezes seguidas.
                Por segurança, o acesso de administrador ficou bloqueado por %d minutos e todas as sessões abertas foram encerradas.

                Se foi você, é só esperar e entrar de novo.
                Se NÃO foi você, troque a senha do super admin no servidor o quanto antes.
                """.formatted(AuthService.MAX_TENTATIVAS_SUPER_ADMIN, minutos);
        String html = """
                <div style="font-family:Arial,Helvetica,sans-serif;max-width:520px;margin:0 auto;padding:32px;color:#0b0b0b">
                  <p style="font-size:20px;font-weight:bold;margin:0 0 20px">Alerta de segurança</p>
                  <p style="font-size:15px;line-height:1.6">Alguém errou a senha do <strong>super admin</strong> %d vezes seguidas.</p>
                  <p style="font-size:15px;line-height:1.6">Por segurança, o acesso ficou bloqueado por <strong>%d minutos</strong> e as sessões abertas foram encerradas.</p>
                  <p style="font-size:13px;line-height:1.6;color:#505050">Se foi você, é só esperar e entrar de novo. Se não foi, troque a senha do super admin no servidor o quanto antes.</p>
                </div>
                """.formatted(AuthService.MAX_TENTATIVAS_SUPER_ADMIN, minutos);
        return enviar(para, assunto, texto, html, "Barber SaaS");
    }

    // ------------------------------------------------------------ cadastro de barbearias (plataforma)

    private static final String PLATAFORMA = "Barber SaaS";

    /** Para o dono que acabou de se cadastrar pelo link: "recebemos, aguarde a aprovação". */
    public boolean enviarCadastroRecebido(String para, String nomePessoa, String nomeBarbearia) {
        return enviarSimples(para, "Recebemos o cadastro da " + nomeBarbearia,
                "Olá, " + primeiroNome(nomePessoa) + "!",
                "Recebemos o cadastro da <strong>" + esc(nomeBarbearia) + "</strong>. Agora é com a gente: vamos analisar e você recebe outro e-mail assim que o site for liberado.",
                null, null,
                "Se não foi você que fez este cadastro, é só ignorar este e-mail.");
    }

    /** Para você (super admin): tem barbearia nova esperando aprovação. */
    public boolean enviarNovoCadastroParaAdmin(String para, String nomeBarbearia, String slug, String nomeDono,
                                               String emailDono, String whatsapp) {
        return enviarSimples(para, "Nova barbearia esperando aprovação: " + nomeBarbearia,
                "Cadastro novo na plataforma",
                "<strong>" + esc(nomeBarbearia) + "</strong> (endereço: " + esc(slug) + ")<br>"
                        + "Dono: " + esc(nomeDono) + " · " + esc(emailDono)
                        + (whatsapp == null || whatsapp.isBlank() ? "" : " · WhatsApp " + esc(whatsapp)),
                null, null,
                "Entre no painel da plataforma para aprovar ou recusar.");
    }

    /** Para o dono: cadastro aprovado, site no ar. */
    public boolean enviarBarbeariaAprovada(String para, String nomePessoa, String nomeBarbearia,
                                           String linkPainel, String linkSite) {
        return enviarSimples(para, nomeBarbearia + " · Seu site foi aprovado!",
                "Olá, " + primeiroNome(nomePessoa) + "!",
                "Boa notícia: a <strong>" + esc(nomeBarbearia) + "</strong> foi aprovada e o site já está no ar em "
                        + "<a href=\"" + esc(linkSite) + "\">" + esc(linkSite) + "</a>.<br><br>"
                        + "Entre no painel com o e-mail e a senha do cadastro para colocar logo, serviços, horários e barbeiros.",
                "Entrar no painel", linkPainel,
                "Qualquer dúvida, é só responder este e-mail.");
    }

    /** Para o dono: cadastro recusado. */
    public boolean enviarCadastroRecusado(String para, String nomePessoa, String nomeBarbearia) {
        return enviarSimples(para, "Sobre o cadastro da " + nomeBarbearia,
                "Olá, " + primeiroNome(nomePessoa) + "!",
                "Analisamos o cadastro da <strong>" + esc(nomeBarbearia) + "</strong> e, por enquanto, não conseguimos liberar o site.",
                null, null,
                "Se achar que foi um engano, é só responder este e-mail que a gente conversa.");
    }

    /** Monta um e-mail curto no mesmo visual dos outros. Os textos em HTML já chegam escapados. */
    private boolean enviarSimples(String para, String assunto, String saudacao, String corpoHtml,
                                  String botao, String link, String rodape) {
        String corpoTexto = HtmlUtils.htmlUnescape(corpoHtml.replace("<br>", "\n").replaceAll("<[^>]+>", ""));
        if (!configurado()) {
            log.warn("[E-MAIL NÃO CONFIGURADO] Para {}: {} | {}{}", para, assunto, corpoTexto,
                    link == null ? "" : " | " + link);
            return false;
        }
        String texto = saudacao + "\n\n" + corpoTexto
                + (link == null ? "" : "\n\n" + botao + ": " + link)
                + "\n\n" + rodape + "\n";
        String botaoHtml = link == null ? "" : """
                  <p style="margin:32px 0">
                    <a href="%s" style="background:#0b0b0b;color:#ffffff;padding:14px 28px;text-decoration:none;font-size:13px;letter-spacing:2px;text-transform:uppercase">%s</a>
                  </p>
                """.formatted(esc(link), esc(botao));
        String html = """
                <div style="font-family:Arial,Helvetica,sans-serif;max-width:520px;margin:0 auto;padding:32px;color:#0b0b0b">
                  <p style="font-family:Georgia,serif;font-size:22px;margin:0 0 24px">%s</p>
                  <p style="font-size:15px;line-height:1.6">%s</p>
                  <p style="font-size:15px;line-height:1.6">%s</p>
                  %s
                  <p style="font-size:13px;line-height:1.6;color:#505050">%s</p>
                </div>
                """.formatted(PLATAFORMA, esc(saudacao), corpoHtml, botaoHtml, esc(rodape));
        return enviar(para, assunto, texto, html, PLATAFORMA);
    }

    private static String primeiroNome(String nome) {
        return nome == null ? "" : nome.trim().split("\\s+")[0];
    }

    private static String esc(String s) {
        return s == null ? "" : HtmlUtils.htmlEscape(s);
    }

    private boolean enviar(String para, String assunto, String texto, String html, String nomeRemetente) {
        JavaMailSender sender = mailSender.getIfAvailable();
        try {
            MimeMessage msg = sender.createMimeMessage();
            MimeMessageHelper h = new MimeMessageHelper(msg, true, "UTF-8");
            h.setFrom(remetente, nomeRemetente);
            h.setTo(para);
            h.setSubject(assunto);
            h.setText(texto, html);
            sender.send(msg);
            return true;
        } catch (MailException | jakarta.mail.MessagingException | java.io.UnsupportedEncodingException e) {
            // Não mostramos o erro para quem pediu (a resposta é sempre a mesma), só registramos.
            log.error("Falha ao enviar e-mail para {}: {}", para, e.getMessage());
            return false;
        }
    }
}
