package com.av.assembleia.controller;

import com.av.assembleia.model.*;
import com.av.assembleia.repository.*;
import com.av.assembleia.security.AdminAccessGuard;
import com.av.assembleia.service.VotacaoService;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;

import java.nio.charset.StandardCharsets;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.stream.Collectors;

/**
 * Painel de Relatórios e Auditoria (RF3): lista de presença digital, relatório de votação
 * por pauta com dados técnicos de conexão, e geração de ata automática (resumo textual
 * dos fatos registados pelo sistema — não há transcrição de áudio neste protótipo).
 */
@Controller
public class AdminRelatorioController {

    private static final DateTimeFormatter FMT = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm:ss");

    private final ReuniaoRepository reuniaoRepository;
    private final PresencaRepository presencaRepository;
    private final VotoRepository votoRepository;
    private final VotacaoRepository votacaoRepository;
    private final UnidadeRepository unidadeRepository;
    private final ProcuracaoRepository procuracaoRepository;
    private final VotacaoService votacaoService;
    private final AdminAccessGuard adminAccessGuard;

    public AdminRelatorioController(ReuniaoRepository reuniaoRepository, PresencaRepository presencaRepository,
                                     VotoRepository votoRepository, VotacaoRepository votacaoRepository,
                                     UnidadeRepository unidadeRepository, ProcuracaoRepository procuracaoRepository,
                                     VotacaoService votacaoService, AdminAccessGuard adminAccessGuard) {
        this.reuniaoRepository = reuniaoRepository;
        this.presencaRepository = presencaRepository;
        this.votoRepository = votoRepository;
        this.votacaoRepository = votacaoRepository;
        this.unidadeRepository = unidadeRepository;
        this.procuracaoRepository = procuracaoRepository;
        this.votacaoService = votacaoService;
        this.adminAccessGuard = adminAccessGuard;
    }

    @GetMapping("/admin/reunioes/{id}/relatorio")
    public String relatorio(@PathVariable Long id, @AuthenticationPrincipal UserDetails userDetails, Model model) {
        Reuniao reuniao = carregarComPermissao(id, userDetails);

        Map<Long, String> unidadesPorUsuario = mapaUnidadesPorUsuario(reuniao);
        List<Presenca> presencas = presencaRepository.findByReuniaoIdOrderByEntradaAsc(id);
        List<PautaRelatorio> pautas = montarRelatorioPorPauta(reuniao, unidadesPorUsuario);

        model.addAttribute("reuniao", reuniao);
        model.addAttribute("presencas", presencas);
        model.addAttribute("pautasRelatorio", pautas);
        model.addAttribute("ata", gerarAta(reuniao, presencas, pautas));
        return "admin-relatorio";
    }

    @GetMapping("/admin/reunioes/{id}/relatorio/ata.txt")
    public ResponseEntity<byte[]> baixarAta(@PathVariable Long id, @AuthenticationPrincipal UserDetails userDetails) {
        Reuniao reuniao = carregarComPermissao(id, userDetails);
        Map<Long, String> unidadesPorUsuario = mapaUnidadesPorUsuario(reuniao);
        List<Presenca> presencas = presencaRepository.findByReuniaoIdOrderByEntradaAsc(id);
        List<PautaRelatorio> pautas = montarRelatorioPorPauta(reuniao, unidadesPorUsuario);
        String ata = gerarAta(reuniao, presencas, pautas);

        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType("text/plain; charset=UTF-8"))
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"ata-reuniao-" + id + ".txt\"")
                .body(ata.getBytes(StandardCharsets.UTF_8));
    }

    @GetMapping("/admin/reunioes/{id}/relatorio/logs.csv")
    public ResponseEntity<byte[]> exportarLogs(@PathVariable Long id, @AuthenticationPrincipal UserDetails userDetails) {
        Reuniao reuniao = carregarComPermissao(id, userDetails);
        Map<Long, String> unidadesPorUsuario = mapaUnidadesPorUsuario(reuniao);
        List<PautaRelatorio> pautas = montarRelatorioPorPauta(reuniao, unidadesPorUsuario);

        StringBuilder csv = new StringBuilder("pauta;unidade;usuario;peso;opcao;horario;ip;user_agent\n");
        for (PautaRelatorio pr : pautas) {
            for (LinhaVoto v : pr.votos()) {
                csv.append(csvEscape(pr.pauta().getTitulo())).append(';')
                        .append(csvEscape(v.unidade())).append(';')
                        .append(csvEscape(v.nomeUsuario())).append(';')
                        .append(v.peso()).append(';')
                        .append(csvEscape(v.opcaoTexto() == null ? "(sigiloso)" : v.opcaoTexto())).append(';')
                        .append(v.horario().format(FMT)).append(';')
                        .append(csvEscape(v.ip())).append(';')
                        .append(csvEscape(v.userAgent())).append('\n');
            }
        }

        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType("text/csv; charset=UTF-8"))
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"logs-reuniao-" + id + ".csv\"")
                .body(csv.toString().getBytes(StandardCharsets.UTF_8));
    }

    private Reuniao carregarComPermissao(Long id, UserDetails userDetails) {
        Reuniao reuniao = reuniaoRepository.findComPautasById(id)
                .orElseThrow(() -> new RuntimeException("Reunião não encontrada."));
        adminAccessGuard.checarAcesso(userDetails, reuniao.getCondominio());

        // Mesmo motivo do AdminController.detalheReuniao: encerra na hora qualquer votação já
        // expirada que ninguém tenha "tocado" ainda visitando a sala.
        for (Pauta pauta : reuniao.getPautas()) {
            votacaoService.finalizarSeExpirada(pauta.getVotacao());
        }

        return reuniao;
    }

    // Resolve, para cada usuário, a(s) unidade(s) que ele representa nesta reunião —
    // as próprias e as recebidas por procuração — para exibir no relatório de votação.
    private Map<Long, String> mapaUnidadesPorUsuario(Reuniao reuniao) {
        Map<Long, List<String>> mapa = new HashMap<>();

        for (Unidade unidade : unidadeRepository.findByCondominioIdOrderByIdentificacao(reuniao.getCondominio().getId())) {
            for (UnidadeUsuario vinculo : unidade.getVinculos()) {
                mapa.computeIfAbsent(vinculo.getUsuario().getId(), k -> new ArrayList<>()).add(unidade.getIdentificacao());
            }
        }

        for (Procuracao procuracao : procuracaoRepository.findByReuniaoId(reuniao.getId())) {
            mapa.computeIfAbsent(procuracao.getProcurador().getId(), k -> new ArrayList<>())
                    .add(procuracao.getUnidade().getIdentificacao() + " (procuração)");
        }

        return mapa.entrySet().stream()
                .collect(Collectors.toMap(Map.Entry::getKey, e -> String.join(", ", e.getValue())));
    }

    private List<PautaRelatorio> montarRelatorioPorPauta(Reuniao reuniao, Map<Long, String> unidadesPorUsuario) {
        List<PautaRelatorio> resultado = new ArrayList<>();
        for (Pauta pauta : reuniao.getPautas()) {
            if (pauta.getVotacao() == null) {
                resultado.add(new PautaRelatorio(pauta, null, List.of(), List.of()));
                continue;
            }

            // Rebusca a votação isoladamente para trazer "opcoes" carregado (necessário em
            // apurarResultado). reuniaoRepository.findComPautasById não traz isso de propósito —
            // ver comentário em ReuniaoRepository sobre o produto cartesiano com "pautas".
            Votacao votacao = votacaoRepository.findById(pauta.getVotacao().getId()).orElseThrow();

            boolean aberta = votacao.getVisibilidade() == Visibilidade.ABERTA;
            List<LinhaVoto> votos = votoRepository.findByVotacaoIdOrderByCriadoEmAsc(votacao.getId()).stream()
                    .map(v -> new LinhaVoto(
                            unidadesPorUsuario.getOrDefault(v.getUsuario().getId(), "—"),
                            v.getUsuario().getNome(),
                            v.getPesoAplicado(),
                            aberta ? v.getOpcao().getTexto() : null,
                            v.getCriadoEm(),
                            v.getIp(),
                            v.getUserAgent()))
                    .collect(Collectors.toList());

            List<VotacaoService.ResultadoOpcao> apuracao =
                    (votacao.getStatus() == StatusVotacao.ENCERRADA || votacao.getStatus() == StatusVotacao.ANULADA)
                            ? votacaoService.apurarResultado(votacao)
                            : List.of();

            resultado.add(new PautaRelatorio(pauta, votacao, votos, apuracao));
        }
        return resultado;
    }

    private String gerarAta(Reuniao reuniao, List<Presenca> presencas, List<PautaRelatorio> pautas) {
        StringBuilder ata = new StringBuilder();
        ata.append("ATA DA REUNIÃO — ").append(reuniao.getTitulo()).append('\n');
        ata.append("Condomínio: ").append(reuniao.getCondominio().getNome()).append('\n');
        ata.append("Data/Hora: ").append(reuniao.getDataHora().format(FMT)).append('\n');
        ata.append("Ambiente: Assembleia Virtual (videoconferência embutida — sala '")
                .append(reuniao.getJitsiRoom()).append("')\n\n");

        ata.append("1. PRESENÇA\n");
        long totalPresentes = presencas.stream().map(p -> p.getUsuario().getId()).distinct().count();
        ata.append("Total de participantes com entrada registada: ").append(totalPresentes).append('\n');
        for (Presenca p : presencas) {
            ata.append("  - ").append(p.getUsuario().getNome())
                    .append(" | entrada: ").append(p.getEntrada().format(FMT))
                    .append(" | saída: ").append(p.getSaida() != null ? p.getSaida().format(FMT) : "(em andamento)")
                    .append(" | IP: ").append(p.getIp())
                    .append('\n');
        }

        ata.append("\n2. PAUTAS E DELIBERAÇÕES\n");
        int i = 1;
        for (PautaRelatorio pr : pautas) {
            ata.append(i++).append(". ").append(pr.pauta().getTitulo()).append('\n');
            if (pr.pauta().getDescricao() != null && !pr.pauta().getDescricao().isBlank()) {
                ata.append("   ").append(pr.pauta().getDescricao()).append('\n');
            }
            if (pr.votacao() == null) {
                ata.append("   (sem votação configurada)\n\n");
                continue;
            }
            ata.append("   Votação: ").append(pr.votacao().getTipoResposta())
                    .append(" · ").append(pr.votacao().getVisibilidade())
                    .append(" · status: ").append(pr.votacao().getStatus()).append('\n');
            if (pr.votacao().getStatus() == StatusVotacao.ANULADA) {
                ata.append("   Motivo da anulação: ").append(pr.votacao().getMotivoAnulacao()).append('\n');
            }
            if (!pr.resultado().isEmpty()) {
                ata.append("   Resultado apurado:\n");
                for (VotacaoService.ResultadoOpcao r : pr.resultado()) {
                    ata.append("     - ").append(r.opcao().getTexto())
                            .append(": ").append(r.pesoTotal()).append(" pontos (")
                            .append(r.quantidadeVotos()).append(" votos)\n");
                }
            }
            ata.append('\n');
        }

        ata.append("3. ENCERRAMENTO\n");
        ata.append("Esta ata foi gerada automaticamente pelo sistema Assembleia Virtual a partir dos registos\n");
        ata.append("de presença, voto e horário mantidos pela plataforma. Não constitui transcrição literal das\n");
        ata.append("falas (recurso de transcrição de áudio não incluído neste protótipo acadêmico).\n");

        return ata.toString();
    }

    private String csvEscape(String valor) {
        if (valor == null) {
            return "";
        }
        return valor.replace(";", ",").replace("\n", " ").replace("\r", "");
    }

    public record LinhaVoto(String unidade, String nomeUsuario, int peso, String opcaoTexto,
                             java.time.LocalDateTime horario, String ip, String userAgent) {
    }

    public record PautaRelatorio(Pauta pauta, Votacao votacao, List<LinhaVoto> votos,
                                  List<VotacaoService.ResultadoOpcao> resultado) {
    }
}
