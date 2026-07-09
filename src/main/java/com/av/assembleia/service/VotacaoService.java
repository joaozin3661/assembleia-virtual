package com.av.assembleia.service;

import com.av.assembleia.model.*;
import com.av.assembleia.repository.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

@Service
public class VotacaoService {

    private final VotacaoRepository votacaoRepository;
    private final OpcaoVotoRepository opcaoVotoRepository;
    private final VotoRepository votoRepository;
    private final UsuarioRepository usuarioRepository;
    private final ProcuracaoRepository procuracaoRepository;
    private final PresencaRepository presencaRepository;

    public VotacaoService(VotacaoRepository votacaoRepository, OpcaoVotoRepository opcaoVotoRepository,
                          VotoRepository votoRepository, UsuarioRepository usuarioRepository,
                          ProcuracaoRepository procuracaoRepository, PresencaRepository presencaRepository) {
        this.votacaoRepository = votacaoRepository;
        this.opcaoVotoRepository = opcaoVotoRepository;
        this.votoRepository = votoRepository;
        this.usuarioRepository = usuarioRepository;
        this.procuracaoRepository = procuracaoRepository;
        this.presencaRepository = presencaRepository;
    }

    @Transactional
    public Voto registrarVoto(Long votacaoId, Long opcaoId, String emailUsuario, String ip, String userAgent) {
        // 1. Valida a Votação
        Votacao votacao = votacaoRepository.findById(votacaoId)
                .orElseThrow(() -> new RuntimeException("Votação não encontrada."));

        if (!votacao.aceitaVotos()) {
            throw new RuntimeException("Esta votação não está ativa ou o tempo já expirou.");
        }

        // 2. Valida o Utilizador e duplicidade de voto
        Usuario usuario = usuarioRepository.findComVinculosByEmail(emailUsuario)
                .orElseThrow(() -> new RuntimeException("Utilizador não encontrado."));

        if (votoRepository.existsByVotacaoIdAndUsuarioId(votacaoId, usuario.getId())) {
            throw new RuntimeException("Já registou o seu voto nesta pauta.");
        }

        // 2.1 Exige presença ativa na sala (RF2: "restringir a votação a usuários presentes
        // na sala durante o tempo estipulado"). Sem isso, um link direto para /votacao/votar
        // bypassaria a sala e deixaria votar sem nunca ter entrado na reunião.
        Long reuniaoId = votacao.getPauta().getReuniao().getId();
        boolean presenteNaSala = presencaRepository
                .findFirstByReuniaoIdAndUsuarioIdAndSaidaIsNull(reuniaoId, usuario.getId())
                .isPresent();
        if (!presenteNaSala) {
            throw new RuntimeException("Você precisa estar presente na sala da reunião para votar.");
        }

        OpcaoVoto opcao = opcaoVotoRepository.findById(opcaoId)
                .orElseThrow(() -> new RuntimeException("Opção de voto inválida."));

        // 3. Calcula o Peso Dinâmico (onde entra a diferença do Convidado e do Procurador)
        int pesoCalculado = calcularPesoDoVoto(usuario, votacao.getPauta().getReuniao());

        // 4. Salva o Registo Oficial Imutável
        Voto voto = new Voto(votacao, usuario, opcao, pesoCalculado, ip, userAgent);
        return votoRepository.save(voto);
    }

    // Se o tempo já correu mas o status ainda está ATIVA (ninguém acionou o encerramento),
    // esta chamada "fecha" a votação assim que alguém acessa a sala/relatório.
    @Transactional
    public Votacao finalizarSeExpirada(Votacao votacao) {
        if (votacao != null && votacao.isExpirada()) {
            votacao.setStatus(StatusVotacao.ENCERRADA);
            votacaoRepository.save(votacao);
        }
        return votacao;
    }

    public List<ResultadoOpcao> apurarResultado(Votacao votacao) {
        List<Voto> votos = votoRepository.findByVotacaoId(votacao.getId());
        Map<Long, List<Voto>> votosPorOpcao = votos.stream()
                .collect(java.util.stream.Collectors.groupingBy(v -> v.getOpcao().getId()));

        List<ResultadoOpcao> resultado = new ArrayList<>();
        for (OpcaoVoto opcao : votacao.getOpcoes()) {
            List<Voto> votosDaOpcao = votosPorOpcao.getOrDefault(opcao.getId(), List.of());
            int pesoTotal = votosDaOpcao.stream().mapToInt(Voto::getPesoAplicado).sum();
            resultado.add(new ResultadoOpcao(opcao, pesoTotal, votosDaOpcao.size()));
        }
        return resultado;
    }

    public record ResultadoOpcao(OpcaoVoto opcao, int pesoTotal, int quantidadeVotos) {
    }

    private int calcularPesoDoVoto(Usuario usuario, Reuniao reuniao) {
        // O Convidado pode votar para constar na ata, mas o sistema crava peso ZERO
        if (usuario.getPapel() == Papel.CONVIDADO) {
            return 0;
        }

        int pesoTotal = 0;

        // Soma os pesos das unidades próprias no condomínio da reunião
        pesoTotal += usuario.getVinculos().stream()
                .filter(v -> v.getUnidade().getCondominio().getId().equals(reuniao.getCondominio().getId()))
                .filter(v -> !v.getUnidade().isInadimplente()) // Regra vital: Inadimplentes não contam!
                .mapToInt(v -> v.getUnidade().getPeso())
                .sum();

        // Se ele for Procurador de alguém nesta reunião, soma também esses pesos
        pesoTotal += procuracaoRepository.findByReuniaoIdAndProcuradorId(reuniao.getId(), usuario.getId()).stream()
                .filter(p -> !p.getUnidade().isInadimplente())
                .mapToInt(p -> p.getUnidade().getPeso())
                .sum();

        return pesoTotal;
    }
}