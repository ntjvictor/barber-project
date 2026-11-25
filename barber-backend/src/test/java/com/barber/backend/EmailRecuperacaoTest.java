package com.barber.backend;

import jakarta.mail.Session;
import jakarta.mail.internet.MimeMessage;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import java.io.ByteArrayOutputStream;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** "Esqueci a senha" manda e-mail de verdade quando o SMTP está configurado (aqui, simulado). */
@TestPropertySource(properties = {"spring.mail.host=smtp.teste.test", "app.mail.from=nao-responda@barber.test"})
class EmailRecuperacaoTest extends ApiTestSupport {

    @MockitoBean
    JavaMailSender mailSender;

    String slug;

    @BeforeEach
    void preparar() throws Exception {
        when(mailSender.createMimeMessage()).thenAnswer(inv -> new MimeMessage((Session) null));
        slug = novoSlug();
        criarBarbearia(slug, "dono@em.test");
        registrar(slug, "Ana Souza", "ana@em.test", novoCpf());
    }

    @Test
    void enviaOLinkPorEmail() throws Exception {
        postJson("/api/auth/" + slug + "/forgot-password", Map.of("email", "ana@em.test"), null).andExpect(status().isOk());

        ArgumentCaptor<MimeMessage> enviado = ArgumentCaptor.forClass(MimeMessage.class);
        verify(mailSender).send(enviado.capture());
        MimeMessage msg = enviado.getValue();

        assertThat(msg.getAllRecipients()[0].toString()).isEqualTo("ana@em.test");
        assertThat(msg.getSubject()).contains("Criar nova senha");
        ByteArrayOutputStream conteudo = new ByteArrayOutputStream();
        msg.writeTo(conteudo);
        assertThat(conteudo.toString()).contains("/" + slug + "/redefinir-senha?token=");
    }

    @Test
    void emailInexistenteNaoEnviaNadaMasRespondeIgual() throws Exception {
        postJson("/api/auth/" + slug + "/forgot-password", Map.of("email", "ninguem@em.test"), null).andExpect(status().isOk());
        verify(mailSender, never()).send(any(MimeMessage.class));
    }

    @Test
    void quintaSenhaErradaMandaAvisoDeInvasaoComLink() throws Exception {
        for (int i = 0; i < 5; i++) {
            postJson("/api/auth/" + slug + "/login", Map.of("login", "ana@em.test", "password", "errada-000"), null)
                    .andExpect(status().is(i < 4 ? 401 : 423));
        }
        ArgumentCaptor<MimeMessage> enviado = ArgumentCaptor.forClass(MimeMessage.class);
        verify(mailSender, times(1)).send(enviado.capture());
        MimeMessage msg = enviado.getValue();
        assertThat(msg.getAllRecipients()[0].toString()).isEqualTo("ana@em.test");
        assertThat(msg.getSubject()).contains("suspeita de invas");
        ByteArrayOutputStream conteudo = new ByteArrayOutputStream();
        msg.writeTo(conteudo);
        assertThat(conteudo.toString()).contains("/" + slug + "/redefinir-senha?token=");

        // Tentar de novo com a conta bloqueada não manda outro e-mail
        postJson("/api/auth/" + slug + "/login", Map.of("login", "ana@em.test", "password", "errada-000"), null)
                .andExpect(status().isLocked());
        verify(mailSender, times(1)).send(any(MimeMessage.class));
    }
}
