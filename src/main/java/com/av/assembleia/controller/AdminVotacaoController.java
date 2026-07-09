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
    public String formVotacao(@PathVariable Long pautaId, @AuthenticationPrincipal UserDetails userDetails,
                               Model model, RedirectAttributes attributes) {
        Pauta pauta = pautaRepository.findById(pautaId)
                .orElseThrow(() -> new RuntimeException("Pauta não encontrada."));
        adminAccessGuard.checarAcesso(userDetails, pauta.getReuniao().getCondominio());

        if (pauta.getVotacao() != null && pauta.getVotacao().getStatus() != StatusVotacao.AGUARDANDO) {
            attributes.addFlashAttribute("erro", "Esta votação já foi iniciada e não pode mais ser alterada.");
            return "redirect:/admin/reunioes/" + pauta.getReuniao().getId();
        }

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

        if (duracaoMin < 1) {
            attributes.addFlashAttribute("erro", "A duração da votação deve ser de ao menos 1 minuto.");
            return "redirect:/admin/pautas/" + pautaId + "/votacao/novo";
        }

        Votacao votacaoExistente = pauta.getVotacao();
        if (votacaoExistente != null && votacaoExistente.getStatus() != StatusVotacao.AGUARDANDO) {
            attributes.addFlashAttribute("erro", "Esta votação já foi iniciada e não pode mais ser alterada.");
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

        // Se já existe uma votação AGUARDANDO para esta pauta, edita-a no lugar (substituindo as
        // opções antigas) em vez de criar uma nova — assim o admin pode corrigir tipo, visibilidade,
        // duração ou opções antes de iniciar, sem precisar anular e recomeçar.
        Votacao votacao;
        if (votacaoExistente != null) {
            votacao = votacaoExistente;
            votacao.setTipoResposta(tipoResposta);
            votacao.setVisibilidade(visibilidade);
            votacao.setDuracaoSeg(duracaoMin * 60);
            votacao.getOpcoes().clear();
        } else {
            votacao = new Votacao(pauta, tipoResposta, visibilidade, duracaoMin * 60);
            pauta.setVotacao(votacao);
        }

        int ordem = 1;
        for (String texto : textosOpcoes) {
            votacao.getOpcoes().add(new OpcaoVoto(votacao, texto, ordem++));
        }

        if ("iniciar".equals(acao)) {
            if (votacaoRepository.existsByPautaReuniaoIdAndStatus(pauta.getReuniao().getId(), StatusVotacao.ATIVA)) {
                attributes.addFlashAttribute("erro", "Já existe uma votação ativa nesta reunião. Encerre-a antes de iniciar outra.");
                return "redirect:/admin/reunioes/" + pauta.getReuniao().getId();
            }
            votacao.iniciar();
        }

        votacaoRepository.save(votacao);

        attributes.addFlashAttribute("sucesso", votacaoExistente != null
                ? "Votação atualizada com sucesso!"
                : "Votação configurada com sucesso!");
        return "redirect:/admin/reunioes/" + pauta.getReuniao().getId();
    }

    @PostMapping("/admin/votacoes/{id}/iniciar")
    public String iniciarVotacao(@PathVariable Long id, @AuthenticationPrincipal UserDetails userDetails, RedirectAttributes attributes) {
        Votacao votacao = votacaoRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("Votação não encontrada."));
        adminAccessGuard.checarAcesso(userDetails, votacao.getPauta().getReuniao().getCondominio());

        // Só uma votação ATIVA por vez na mesma reunião — evita que o morador tenha que decidir
        // entre duas pautas simultâneas na sala.
        if (votacaoRepository.existsByPautaReuniaoIdAndStatus(votacao.getPauta().getReuniao().getId(), StatusVotacao.ATIVA)) {
            attributes.addFlashAttribute("erro", "Já existe uma votação ativa nesta reunião. Encerre-a antes de iniciar outra.");
            return "redirect:/admin/reunioes/" + votacao.getPauta().getReuniao().getId();
        }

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
