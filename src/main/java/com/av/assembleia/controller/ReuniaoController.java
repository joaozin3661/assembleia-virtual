package com.av.assembleia.controller;

import com.av.assembleia.model.*;
import com.av.assembleia.repository.*;
import com.av.assembleia.security.AdminAccessGuard;
import com.av.assembleia.service.VotacaoService;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;

import java.util.Comparator;
import java.util.List;
import java.util.stream.Collectors;
import java.util.stream.Stream;

@Controller
public class ReuniaoController {

    private final ReuniaoRepository reuniaoRepository;
    private final UsuarioRepository usuarioRepository;
    private final VotoRepository votoRepository;
    private final VotacaoRepository votacaoRepository;
    private final VotacaoService votacaoService;
    private final ProcuracaoRepository procuracaoRepository;
    private final AdminAccessGuard adminAccessGuard;
    private final PresencaRepository presencaRepository;

    public ReuniaoController(ReuniaoRepository reuniaoRepository, UsuarioRepository usuarioRepository,
                              VotoRepository votoRepository, VotacaoRepository votacaoRepository,
                              VotacaoService votacaoService, ProcuracaoRepository procuracaoRepository,
                              AdminAccessGuard adminAccessGuard, PresencaRepository presencaRepository) {
        this.reuniaoRepository = reuniaoRepository;
        this.usuarioRepository = usuarioRepository;
        this.votoRepository = votoRepository;
        this.votacaoRepository = votacaoRepository;
        this.votacaoService = votacaoService;
        this.procuracaoRepository = procuracaoRepository;
        this.adminAccessGuard = adminAccessGuard;
        this.presencaRepository = presencaRepository;
    }

    @GetMapping("/reunioes")
    public String listarReunioes(@AuthenticationPrincipal UserDetails userDetails, Model model) {
        Usuario usuario = usuarioRepository.findComVinculosByEmail(userDetails.getUsername())
                .orElseThrow(() -> new RuntimeException("Utilizador não encontrado"));

        // Reuniões dos condomínios onde o usuário tem unidade própria
        List<Reuniao> reunioesPorVinculo = usuario.getVinculos().stream()
                .map(v -> v.getUnidade().getCondominio().getId())
                .distinct()
                .flatMap(condominioId -> reuniaoRepository.findByCondominioIdOrderByDataHoraDesc(condominioId).stream())
                .collect(Collectors.toList());

        // Reuniões onde o usuário é apenas procurador de alguma unidade (não tem vínculo próprio no condomínio)
        List<Long> idsReuniaoPorProcuracao = procuracaoRepository.findByProcuradorId(usuario.getId()).stream()
                .map(p -> p.getReuniao().getId())
                .distinct()
                .collect(Collectors.toList());
        List<Reuniao> reunioesPorProcuracao = idsReuniaoPorProcuracao.isEmpty()
                ? List.of()
                : reuniaoRepository.findByIdIn(idsReuniaoPorProcuracao);

        List<Reuniao> reunioes = Stream.concat(reunioesPorVinculo.stream(), reunioesPorProcuracao.stream())
                .collect(Collectors.toMap(Reuniao::getId, r -> r, (a, b) -> a))
                .values().stream()
                .sorted(Comparator.comparing(Reuniao::getDataHora).reversed())
                .collect(Collectors.toList());

        model.addAttribute("reunioes", reunioes);
        return "reunioes-lista";
    }

    @GetMapping("/reuniao/{id}")
    public String entrarSala(@PathVariable Long id, @AuthenticationPrincipal UserDetails userDetails,
                              HttpServletRequest request, Model model) {
        // 1. Identifica o utilizador logado
        Usuario usuario = usuarioRepository.findComVinculosByEmail(userDetails.getUsername())
                .orElseThrow(() -> new RuntimeException("Utilizador não encontrado"));

        // 2. Carrega a reunião
        Reuniao reuniao = reuniaoRepository.findComPautasById(id)
                .orElseThrow(() -> new RuntimeException("Reunião não encontrada"));

        // 2.1 Só entra quem tem unidade no condomínio da reunião, é procurador de alguma
        // unidade dela, ou é admin com vínculo ao condomínio.
        checarAcessoASala(usuario, reuniao, userDetails);

        // 2.2 Registra a entrada na sala (para lista de presença e log de auditoria)
        registrarEntrada(usuario, reuniao, request);

        // 3. Escolhe a pauta "atual": prioriza uma com votação ATIVA; senão, a última pauta cadastrada
        Pauta pautaAtual = escolherPautaAtual(reuniao.getPautas());
        Votacao votacaoAtual = (pautaAtual != null) ? pautaAtual.getVotacao() : null;

        // 3.1 Rebusca a votação isoladamente para trazer as opções de voto já carregadas.
        // reuniaoRepository.findComPautasById não inclui "opcoes" de propósito (ver comentário lá) —
        // fazê-lo junto de "pautas" causaria pautas duplicadas na tela por produto cartesiano.
        if (votacaoAtual != null) {
            votacaoAtual = votacaoRepository.findById(votacaoAtual.getId()).orElse(votacaoAtual);
        }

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

    @PostMapping("/reuniao/{id}/sair")
    public String sairDaSala(@PathVariable Long id, @AuthenticationPrincipal UserDetails userDetails) {
        Usuario usuario = usuarioRepository.findByEmail(userDetails.getUsername())
                .orElseThrow(() -> new RuntimeException("Utilizador não encontrado"));

        presencaRepository.findFirstByReuniaoIdAndUsuarioIdAndSaidaIsNull(id, usuario.getId())
                .ifPresent(presenca -> {
                    presenca.registrarSaida();
                    presencaRepository.save(presenca);
                });

        return "redirect:/painel";
    }

    // Cria um novo registo de presença apenas se o usuário ainda não estiver "dentro" da sala
    // (evita duplicar entradas a cada refresh de página).
    private void registrarEntrada(Usuario usuario, Reuniao reuniao, HttpServletRequest request) {
        boolean jaPresente = presencaRepository
                .findFirstByReuniaoIdAndUsuarioIdAndSaidaIsNull(reuniao.getId(), usuario.getId())
                .isPresent();
        if (!jaPresente) {
            presencaRepository.save(new Presenca(reuniao, usuario, request.getRemoteAddr()));
        }
    }

    private void checarAcessoASala(Usuario usuario, Reuniao reuniao, UserDetails userDetails) {
        boolean temUnidadeNoCondominio = usuario.getVinculos().stream()
                .anyMatch(v -> v.getUnidade().getCondominio().getId().equals(reuniao.getCondominio().getId()));
        if (temUnidadeNoCondominio) {
            return;
        }

        boolean eProcuradorNaReuniao = !procuracaoRepository
                .findByReuniaoIdAndProcuradorId(reuniao.getId(), usuario.getId())
                .isEmpty();
        if (eProcuradorNaReuniao) {
            return;
        }

        if (usuario.getPapel() == Papel.ADMIN) {
            adminAccessGuard.checarAcesso(userDetails, reuniao.getCondominio());
            return;
        }

        throw new AccessDeniedException("Sem permissão para acessar esta reunião.");
    }

    private Pauta escolherPautaAtual(List<Pauta> pautas) {
        if (pautas.isEmpty()) {
            return null;
        }

        // 1. Prioriza uma pauta com votação ATIVA agora
        for (Pauta p : pautas) {
            if (p.getVotacao() != null && p.getVotacao().getStatus() == StatusVotacao.ATIVA) {
                return p;
            }
        }

        // 2. Senão, mantém visível a pauta mais recente cuja votação já foi concluída (ENCERRADA/
        // ANULADA), para o resultado não "sumir" da sala assim que uma nova pauta sem votação
        // ainda configurada for cadastrada.
        Pauta ultimaComVotacaoConcluida = null;
        for (Pauta p : pautas) {
            if (p.getVotacao() != null &&
                    (p.getVotacao().getStatus() == StatusVotacao.ENCERRADA || p.getVotacao().getStatus() == StatusVotacao.ANULADA)) {
                ultimaComVotacaoConcluida = p;
            }
        }
        if (ultimaComVotacaoConcluida != null) {
            return ultimaComVotacaoConcluida;
        }

        // 3. Por fim, cai para a última pauta cadastrada (ainda sem votação configurada)
        return pautas.get(pautas.size() - 1);
    }
}
