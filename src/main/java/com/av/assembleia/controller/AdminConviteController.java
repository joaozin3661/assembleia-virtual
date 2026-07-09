package com.av.assembleia.controller;

import com.av.assembleia.model.*;
import com.av.assembleia.repository.*;
import com.av.assembleia.security.AdminAccessGuard;
import com.av.assembleia.service.EmailService;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Convite em massa (RF6): o administrador importa uma planilha exportada em CSV com os
 * participantes (nome, e-mail, unidade e peso), o sistema cria as unidades que ainda não
 * existirem, gera usuário e senha provisória para cada participante novo, e dispara o
 * e-mail de convite com o link de acesso.
 */
@Controller
@RequestMapping("/admin/condominios/{condominioId}/convite-em-massa")
public class AdminConviteController {

    private final CondominioRepository condominioRepository;
    private final UnidadeRepository unidadeRepository;
    private final UsuarioRepository usuarioRepository;
    private final UnidadeUsuarioRepository unidadeUsuarioRepository;
    private final AdminAccessGuard adminAccessGuard;
    private final PasswordEncoder passwordEncoder;
    private final EmailService emailService;

    public AdminConviteController(CondominioRepository condominioRepository, UnidadeRepository unidadeRepository,
                                   UsuarioRepository usuarioRepository, UnidadeUsuarioRepository unidadeUsuarioRepository,
                                   AdminAccessGuard adminAccessGuard, PasswordEncoder passwordEncoder,
                                   EmailService emailService) {
        this.condominioRepository = condominioRepository;
        this.unidadeRepository = unidadeRepository;
        this.usuarioRepository = usuarioRepository;
        this.unidadeUsuarioRepository = unidadeUsuarioRepository;
        this.adminAccessGuard = adminAccessGuard;
        this.passwordEncoder = passwordEncoder;
        this.emailService = emailService;
    }

    @GetMapping
    public String form(@PathVariable Long condominioId, @AuthenticationPrincipal UserDetails userDetails, Model model) {
        Condominio condominio = condominioRepository.findById(condominioId)
                .orElseThrow(() -> new RuntimeException("Condomínio não encontrado."));
        adminAccessGuard.checarAcesso(userDetails, condominio);

        model.addAttribute("condominio", condominio);
        return "admin-convite-massa";
    }

    @PostMapping
    public String importar(@PathVariable Long condominioId,
                            @RequestParam MultipartFile planilha,
                            @AuthenticationPrincipal UserDetails userDetails,
                            RedirectAttributes attributes) throws IOException {
        Condominio condominio = condominioRepository.findById(condominioId)
                .orElseThrow(() -> new RuntimeException("Condomínio não encontrado."));
        adminAccessGuard.checarAcesso(userDetails, condominio);

        if (planilha.isEmpty()) {
            attributes.addFlashAttribute("erro", "Selecione um arquivo CSV para importar.");
            return "redirect:/admin/condominios/" + condominioId;
        }

        Resultado resultado = processarPlanilha(planilha, condominio);

        String mensagem = String.format(
                "Importação concluída: %d convite(s) enviado(s), %d ignorado(s) (e-mail já cadastrado), %d linha(s) com erro.",
                resultado.criados, resultado.ignorados, resultado.erros.size());
        attributes.addFlashAttribute("sucesso", mensagem);
        if (!resultado.erros.isEmpty()) {
            attributes.addFlashAttribute("erro", "Linhas com problema: " + String.join(" | ", resultado.erros));
        }
        return "redirect:/admin/condominios/" + condominioId;
    }

    // Formato esperado (cabeçalho obrigatório): nome,email,unidade,peso
    // Aceita ";" ou "," como separador (planilhas exportadas do Excel em pt-BR usam ";").
    private Resultado processarPlanilha(MultipartFile planilha, Condominio condominio) throws IOException {
        Resultado resultado = new Resultado();

        Map<String, Unidade> unidadesPorIdentificacao = new HashMap<>();
        for (Unidade unidade : unidadeRepository.findByCondominioIdOrderByIdentificacao(condominio.getId())) {
            unidadesPorIdentificacao.put(unidade.getIdentificacao().toLowerCase(), unidade);
        }

        try (BufferedReader leitor = new BufferedReader(
                new InputStreamReader(planilha.getInputStream(), StandardCharsets.UTF_8))) {

            String cabecalho = leitor.readLine();
            if (cabecalho == null) {
                resultado.erros.add("Arquivo vazio.");
                return resultado;
            }
            String separador = cabecalho.contains(";") ? ";" : ",";

            String linha;
            int numeroLinha = 1;
            while ((linha = leitor.readLine()) != null) {
                numeroLinha++;
                if (linha.isBlank()) {
                    continue;
                }
                processarLinha(linha, separador, numeroLinha, condominio, unidadesPorIdentificacao, resultado);
            }
        }

        return resultado;
    }

    private void processarLinha(String linha, String separador, int numeroLinha, Condominio condominio,
                                 Map<String, Unidade> unidadesPorIdentificacao, Resultado resultado) {
        String[] campos = linha.split(separador, -1);
        if (campos.length < 4) {
            resultado.erros.add("linha " + numeroLinha + " (colunas insuficientes)");
            return;
        }

        String nome = campos[0].trim();
        String email = campos[1].trim().toLowerCase();
        String identificacaoUnidade = campos[2].trim();
        String pesoTexto = campos[3].trim();

        if (nome.isEmpty() || email.isEmpty() || identificacaoUnidade.isEmpty()) {
            resultado.erros.add("linha " + numeroLinha + " (campos obrigatórios em branco)");
            return;
        }

        if (usuarioRepository.existsByEmail(email)) {
            resultado.ignorados++;
            return;
        }

        int peso;
        try {
            peso = pesoTexto.isEmpty() ? 1 : Integer.parseInt(pesoTexto);
        } catch (NumberFormatException e) {
            resultado.erros.add("linha " + numeroLinha + " (peso inválido: '" + pesoTexto + "')");
            return;
        }

        Unidade unidade = unidadesPorIdentificacao.computeIfAbsent(identificacaoUnidade.toLowerCase(),
                k -> unidadeRepository.save(new Unidade(condominio, identificacaoUnidade, peso)));

        String senhaProvisoria = UUID.randomUUID().toString().replace("-", "").substring(0, 10);
        Usuario participante = new Usuario(nome, email, passwordEncoder.encode(senhaProvisoria), Papel.MORADOR);
        participante.setSenhaProvisoria(true);
        usuarioRepository.save(participante);
        unidadeUsuarioRepository.save(new UnidadeUsuario(unidade, participante));

        emailService.enviarConvite(nome, email, senhaProvisoria);
        resultado.criados++;
    }

    private static class Resultado {
        int criados = 0;
        int ignorados = 0;
        List<String> erros = new ArrayList<>();
    }
}
