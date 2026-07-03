package com.av.assembleia.controller;

import com.av.assembleia.model.*;
import com.av.assembleia.repository.*;
import com.av.assembleia.service.VotacaoService;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;

import java.util.List;

@Controller
public class ReuniaoController {

    private final ReuniaoRepository reuniaoRepository;
    private final UsuarioRepository usuarioRepository;
    private final VotoRepository votoRepository;
    private final VotacaoService votacaoService;

    public ReuniaoController(ReuniaoRepository reuniaoRepository, UsuarioRepository usuarioRepository,
                              VotoRepository votoRepository, VotacaoService votacaoService) {
        this.reuniaoRepository = reuniaoRepository;
        this.usuarioRepository = usuarioRepository;
        this.votoRepository = votoRepository;
        this.votacaoService = votacaoService;
    }

    @GetMapping("/reuniao/{id}")
    public String entrarSala(@PathVariable Long id, @AuthenticationPrincipal UserDetails userDetails, Model model) {
        // 1. Identifica o utilizador logado
        Usuario usuario = usuarioRepository.findComVinculosByEmail(userDetails.getUsername())
                .orElseThrow(() -> new RuntimeException("Utilizador não encontrado"));

        // 2. Carrega a reunião
        Reuniao reuniao = reuniaoRepository.findComPautasById(id)
                .orElseThrow(() -> new RuntimeException("Reunião não encontrada"));

        // 3. Escolhe a pauta "atual": prioriza uma com votação ATIVA; senão, a última pauta cadastrada
        Pauta pautaAtual = escolherPautaAtual(reuniao.getPautas());
        Votacao votacaoAtual = (pautaAtual != null) ? pautaAtual.getVotacao() : null;

        // 4. Se o tempo já esgotou mas ninguém encerrou formalmente, fecha agora
        votacaoAtual = votacaoService.finalizarSeExpirada(votacaoAtual);

        boolean jaVotou = false;
        List<VotacaoService.ResultadoOpcao> resultado = null;
        if (votacaoAtual != null) {
            jaVotou = votoRepository.existsByVotacaoIdAndUsuarioId(votacaoAtual.getId(), usuario.getId());
            if (votacaoAtual.getStatus() == StatusVotacao.ENCERRADA || votacaoAtual.getStatus() == StatusVotacao.ANULADA) {
                resultado = votacaoService.apurarResultado(votacaoAtual);
            }
        }

        // 5. Envia tudo para o HTML
        model.addAttribute("reuniao", reuniao);
        model.addAttribute("usuario", usuario);
        model.addAttribute("pauta", pautaAtual);
        model.addAttribute("votacao", votacaoAtual);
        model.addAttribute("jaVotou", jaVotou);
        model.addAttribute("resultado", resultado);

        return "sala-reuniao";
    }

    private Pauta escolherPautaAtual(List<Pauta> pautas) {
        if (pautas.isEmpty()) {
            return null;
        }
        return pautas.stream()
                .filter(p -> p.getVotacao() != null && p.getVotacao().getStatus() == StatusVotacao.ATIVA)
                .findFirst()
                .orElse(pautas.get(pautas.size() - 1));
    }
}
