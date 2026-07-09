package com.av.assembleia.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Service;

/**
 * Disparo de e-mails de convite/credenciais (RF6). Falhas de SMTP (não configurado, indisponível,
 * etc.) são registadas em log e não interrompem o cadastro do usuário — a senha provisória
 * continua disponível ao administrador na tela, como plano B.
 */
@Service
public class EmailService {

    private static final Logger log = LoggerFactory.getLogger(EmailService.class);

    private final JavaMailSender mailSender;

    @Value("${av.app.base-url}")
    private String baseUrl;

    public EmailService(JavaMailSender mailSender) {
        this.mailSender = mailSender;
    }

    public boolean enviarConvite(String nomeDestinatario, String emailDestinatario, String senhaProvisoria) {
        String assunto = "Assembleia Virtual — Acesso à plataforma";
        String corpo = "Olá, " + nomeDestinatario + "!\n\n"
                + "Você foi cadastrado(a) na Assembleia Virtual do seu condomínio.\n\n"
                + "Acesse pelo link: " + baseUrl + "/login\n"
                + "E-mail: " + emailDestinatario + "\n"
                + "Senha provisória: " + senhaProvisoria + "\n\n"
                + "Ao entrar, recomendamos alterar sua senha o quanto antes.\n\n"
                + "Assembleia Virtual";

        return enviar(emailDestinatario, assunto, corpo);
    }

    private boolean enviar(String destinatario, String assunto, String corpo) {
        try {
            SimpleMailMessage mensagem = new SimpleMailMessage();
            mensagem.setTo(destinatario);
            mensagem.setSubject(assunto);
            mensagem.setText(corpo);
            mailSender.send(mensagem);
            return true;
        } catch (RuntimeException e) {
            log.warn("Falha ao enviar e-mail para {}: {}", destinatario, e.getMessage());
            return false;
        }
    }
}
