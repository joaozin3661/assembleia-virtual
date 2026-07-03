package com.av.assembleia.controller;

import com.av.assembleia.model.*;
import com.av.assembleia.repository.PautaRepository;
import com.av.assembleia.repository.VotacaoRepository;
import com.av.assembleia.security.AdminAccessGuard;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.util.ArrayList;
import java.util.List;

@Controller
public class AdminVotacaoController {

    private final PautaRepository pautaRepository;
    private final VotacaoRepository votacaoRepository;
    private final AdminAccessGuard adminAccessGuard;

    public AdminVotacaoController(PautaRepository pautaRepository, VotacaoRepository votacaoRepository,
                                   AdminAccessGuard adminAccessGuard) {
        this.pautaRepository = pautaRepository;
        this.votacaoRepository = votacaoRepository;
        this.adminAccessGuard = adminAccessGuard;
    }

    @GetMapping("/admin/pautas/{pautaId}/votacao/novo")
    public String formVotacao(@PathVariable Long pautaId, @AuthenticationPrincipal UserDetails userDetails, Model model) {
        Pauta pauta = pautaRepository.findById(pautaId)
                .orElseThrow(() -> new RuntimeException("Pauta não encontrada."));
        adminAccessGuard.checarAcesso(userDetails, pauta.getReuniao().getCondominio());
        model.addAttribute("pauta", pauta);
        return "admin-votacao-form";
    }

    @PostMapping("/admin/pautas/{pautaId}/votacao")
    public String salvarVotacao(@PathVariable Long pautaId,
                                 @RequestParam TipoResposta tipoResposta,
                                 @RequestParam Visibilidade visibilidade,
                                 @RequestParam int duracaoMin,
                                 @RequestParam(required = false) List<String> opcoes,
                                 @RequestParam String acao,
                                 @AuthenticationPrincipal UserDetails userDetails,
                                 RedirectAttributes attributes) {

        Pauta pauta = pautaRepository.findById(pautaId)
                .orElseThrow(() -> new RuntimeException("Pauta não encontrada."));
        adminAccessGuard.checarAcesso(userDetails, pauta.getReuniao().getCondominio());

        if (pauta.getVotacao() != null) {
            attributes.addFlashAttribute("erro", "Esta pauta já possui uma votação configurada.");
            return "redirect:/admin/reunioes/" + pauta.getReuniao().getId();
        }

        List<String> textosOpcoes;
        if (tipoResposta == TipoResposta.SIM_NAO_ABSTENCAO) {
            textosOpcoes = List.of("Sim", "Não", "Abstenção");
        } else {
            textosOpcoes = new ArrayList<>();
            if (opcoes != null) {
                for (String opcao : opcoes) {
                    if (opcao != null && !opcao.isBlank()) {
                        textosOpcoes.add(opcao.trim());
                    }
                }
            }
            if (textosOpcoes.size() < 2) {
                attributes.addFlashAttribute("erro", "Informe ao menos duas opções de voto.");
                return "redirect:/admin/pautas/" + pautaId + "/votacao/novo";
            }
        }

        Votacao votacao = new Votacao(pauta, tipoResposta, visibilidade, duracaoMin * 60);
        int ordem = 1;
        for (String texto : textosOpcoes) {
            votacao.getOpcoes().add(new OpcaoVoto(votacao, texto, ordem++));
        }

        if ("iniciar".equals(acao)) {
            votacao.iniciar();
        }

        pauta.setVotacao(votacao);
        votacaoRepository.save(votacao);

        attributes.addFlashAttribute("sucesso", "Votação configurada com sucesso!");
        return "redirect:/admin/reunioes/" + pauta.getReuniao().getId();
    }

    @PostMapping("/admin/votacoes/{id}/iniciar")
    public String iniciarVotacao(@PathVariable Long id, @AuthenticationPrincipal UserDetails userDetails, RedirectAttributes attributes) {
        Votacao votacao = votacaoRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("Votação não encontrada."));
        adminAccessGuard.checarAcesso(userDetails, votacao.getPauta().getReuniao().getCondominio());

        votacao.iniciar();
        votacaoRepository.save(votacao);
        attributes.addFlashAttribute("sucesso", "Votação iniciada!");
        return "redirect:/admin/reunioes/" + votacao.getPauta().getReuniao().getId();
    }

    @PostMapping("/admin/votacoes/{id}/interromper")
    public String interromperVotacao(@PathVariable Long id,
                                      @RequestParam String motivo,
                                      @AuthenticationPrincipal UserDetails userDetails,
                                      RedirectAttributes attributes) {
        Votacao votacao = votacaoRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("Votação não encontrada."));
        adminAccessGuard.checarAcesso(userDetails, votacao.getPauta().getReuniao().getCondominio());

        if (motivo == null || motivo.isBlank()) {
            attributes.addFlashAttribute("erro", "É obrigatório informar a justificativa para interromper a votação.");
            return "redirect:/admin/reunioes/" + votacao.getPauta().getReuniao().getId();
        }

        votacao.anular(motivo.trim());
        votacaoRepository.save(votacao);
        attributes.addFlashAttribute("sucesso", "Votação interrompida e anulada.");
        return "redirect:/admin/reunioes/" + votacao.getPauta().getReuniao().getId();
    }
}
