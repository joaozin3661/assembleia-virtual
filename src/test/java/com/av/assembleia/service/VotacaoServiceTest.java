package com.av.assembleia.service;

import com.av.assembleia.model.*;
import com.av.assembleia.repository.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.LocalDateTime;
import java.util.concurrent.atomic.AtomicLong;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class VotacaoServiceTest {

    @Mock
    private VotacaoRepository votacaoRepository;
    @Mock
    private OpcaoVotoRepository opcaoVotoRepository;
    @Mock
    private VotoRepository votoRepository;
    @Mock
    private UsuarioRepository usuarioRepository;
    @Mock
    private ProcuracaoRepository procuracaoRepository;

    private VotacaoService votacaoService;

    private final AtomicLong proximoId = new AtomicLong(1);

    private Condominio condominio;
    private Reuniao reuniao;
    private Votacao votacao;
    private OpcaoVoto opcao;

    // As entidades JPA só recebem @Id quando persistidas; como os testes são unitários (sem banco),
    // atribuímos um id fake via reflexão para que as comparações de igualdade no service funcionem.
    private void atribuirId(Object entidade, long id) {
        ReflectionTestUtils.setField(entidade, "id", id);
    }

    @BeforeEach
    void setUp() {
        votacaoService = new VotacaoService(votacaoRepository, opcaoVotoRepository, votoRepository,
                usuarioRepository, procuracaoRepository);

        condominio = new Condominio("Condomínio Teste");
        atribuirId(condominio, proximoId.getAndIncrement());

        reuniao = new Reuniao(condominio, "Assembleia Teste", LocalDateTime.now(), "sala-teste");
        atribuirId(reuniao, proximoId.getAndIncrement());

        Pauta pauta = new Pauta(reuniao, "Pauta Teste", "Descrição");
        votacao = new Votacao(pauta, TipoResposta.SIM_NAO_ABSTENCAO, Visibilidade.ABERTA, 60);
        pauta.setVotacao(votacao);
        votacao.iniciar();

        opcao = new OpcaoVoto(votacao, "Sim", 1);
        atribuirId(opcao, proximoId.getAndIncrement());
        votacao.getOpcoes().add(opcao);
    }

    private Usuario criarMorador(String email, Papel papel, Unidade... unidades) {
        Usuario usuario = new Usuario("Nome " + email, email, "hash", papel);
        for (Unidade unidade : unidades) {
            usuario.getVinculos().add(new UnidadeUsuario(unidade, usuario));
        }
        return usuario;
    }

    private void mockarDependenciasPadrao(Usuario usuario) {
        when(votacaoRepository.findById(anyLong())).thenReturn(Optional.of(votacao));
        when(usuarioRepository.findComVinculosByEmail(anyString())).thenReturn(Optional.of(usuario));
        when(votoRepository.existsByVotacaoIdAndUsuarioId(any(), any())).thenReturn(false);
        when(opcaoVotoRepository.findById(anyLong())).thenReturn(Optional.of(opcao));
        when(votoRepository.save(any(Voto.class))).thenAnswer(inv -> inv.getArgument(0));
    }

    @Test
    void moradorComUnidadeEmDiaVotaComPesoDaUnidade() {
        Unidade unidade = new Unidade(condominio, "101", 3);
        Usuario morador = criarMorador("morador@teste.com", Papel.MORADOR, unidade);
        mockarDependenciasPadrao(morador);

        Voto voto = votacaoService.registrarVoto(1L, 1L, "morador@teste.com", "127.0.0.1", "agent");

        assertThat(voto.getPesoAplicado()).isEqualTo(3);
    }

    @Test
    void unidadeInadimplenteNaoContaNoPeso() {
        Unidade unidade = new Unidade(condominio, "102", 5);
        unidade.setInadimplente(true);
        Usuario morador = criarMorador("inadimplente@teste.com", Papel.MORADOR, unidade);
        mockarDependenciasPadrao(morador);

        Voto voto = votacaoService.registrarVoto(1L, 1L, "inadimplente@teste.com", "127.0.0.1", "agent");

        assertThat(voto.getPesoAplicado()).isZero();
    }

    @Test
    void convidadoSempreVotaComPesoZeroMesmoTendoUnidade() {
        Unidade unidade = new Unidade(condominio, "103", 10);
        Usuario convidado = criarMorador("convidado@teste.com", Papel.CONVIDADO, unidade);
        mockarDependenciasPadrao(convidado);

        Voto voto = votacaoService.registrarVoto(1L, 1L, "convidado@teste.com", "127.0.0.1", "agent");

        assertThat(voto.getPesoAplicado()).isZero();
    }

    @Test
    void procuradorSomaPesoDaUnidadeRepresentadaAlemDaPropria() {
        Unidade unidadePropria = new Unidade(condominio, "104", 2);
        Unidade unidadeRepresentada = new Unidade(condominio, "105", 4);
        Usuario procurador = criarMorador("procurador@teste.com", Papel.MORADOR, unidadePropria);
        mockarDependenciasPadrao(procurador);

        Procuracao procuracao = new Procuracao(reuniao, unidadeRepresentada, procurador);
        when(procuracaoRepository.findByReuniaoIdAndProcuradorId(any(), any())).thenReturn(List.of(procuracao));

        Voto voto = votacaoService.registrarVoto(1L, 1L, "procurador@teste.com", "127.0.0.1", "agent");

        assertThat(voto.getPesoAplicado()).isEqualTo(6);
    }

    @Test
    void procuracaoDeUnidadeInadimplenteNaoSomaPeso() {
        Unidade unidadePropria = new Unidade(condominio, "106", 2);
        Unidade unidadeInadimplente = new Unidade(condominio, "107", 9);
        unidadeInadimplente.setInadimplente(true);
        Usuario procurador = criarMorador("procurador2@teste.com", Papel.MORADOR, unidadePropria);
        mockarDependenciasPadrao(procurador);

        Procuracao procuracao = new Procuracao(reuniao, unidadeInadimplente, procurador);
        when(procuracaoRepository.findByReuniaoIdAndProcuradorId(any(), any())).thenReturn(List.of(procuracao));

        Voto voto = votacaoService.registrarVoto(1L, 1L, "procurador2@teste.com", "127.0.0.1", "agent");

        assertThat(voto.getPesoAplicado()).isEqualTo(2);
    }

    @Test
    void naoPermiteVotarDuasVezesNaMesmaVotacao() {
        Unidade unidade = new Unidade(condominio, "108", 1);
        Usuario morador = criarMorador("duplicado@teste.com", Papel.MORADOR, unidade);

        when(votacaoRepository.findById(anyLong())).thenReturn(Optional.of(votacao));
        when(usuarioRepository.findComVinculosByEmail(anyString())).thenReturn(Optional.of(morador));
        when(votoRepository.existsByVotacaoIdAndUsuarioId(any(), any())).thenReturn(true);

        assertThatThrownBy(() ->
                votacaoService.registrarVoto(1L, 1L, "duplicado@teste.com", "127.0.0.1", "agent")
        ).isInstanceOf(RuntimeException.class)
         .hasMessageContaining("Já registou o seu voto");
    }

    @Test
    void naoAceitaVotoQuandoVotacaoAindaNaoFoiIniciada() {
        Pauta pautaAguardando = new Pauta(reuniao, "Outra Pauta", "Descrição");
        Votacao votacaoAguardando = new Votacao(pautaAguardando, TipoResposta.SIM_NAO_ABSTENCAO, Visibilidade.ABERTA, 60);
        pautaAguardando.setVotacao(votacaoAguardando);
        // Não chama iniciar(): status continua AGUARDANDO

        when(votacaoRepository.findById(anyLong())).thenReturn(Optional.of(votacaoAguardando));

        assertThatThrownBy(() ->
                votacaoService.registrarVoto(2L, 1L, "qualquer@teste.com", "127.0.0.1", "agent")
        ).isInstanceOf(RuntimeException.class)
         .hasMessageContaining("não está ativa");
    }

    @Test
    void apurarResultadoSomaPesoEQuantidadePorOpcao() {
        OpcaoVoto opcaoSim = opcao;
        OpcaoVoto opcaoNao = new OpcaoVoto(votacao, "Não", 2);
        atribuirId(opcaoNao, proximoId.getAndIncrement());
        votacao.getOpcoes().add(opcaoNao);

        Usuario u1 = criarMorador("u1@teste.com", Papel.MORADOR);
        Usuario u2 = criarMorador("u2@teste.com", Papel.MORADOR);
        Usuario u3 = criarMorador("u3@teste.com", Papel.MORADOR);

        Voto voto1 = new Voto(votacao, u1, opcaoSim, 3, "127.0.0.1", "agent");
        Voto voto2 = new Voto(votacao, u2, opcaoSim, 2, "127.0.0.1", "agent");
        Voto voto3 = new Voto(votacao, u3, opcaoNao, 5, "127.0.0.1", "agent");

        when(votoRepository.findByVotacaoId(any())).thenReturn(List.of(voto1, voto2, voto3));

        List<VotacaoService.ResultadoOpcao> resultado = votacaoService.apurarResultado(votacao);

        VotacaoService.ResultadoOpcao resultadoSim = resultado.stream()
                .filter(r -> r.opcao() == opcaoSim).findFirst().orElseThrow();
        VotacaoService.ResultadoOpcao resultadoNao = resultado.stream()
                .filter(r -> r.opcao() == opcaoNao).findFirst().orElseThrow();

        assertThat(resultadoSim.pesoTotal()).isEqualTo(5);
        assertThat(resultadoSim.quantidadeVotos()).isEqualTo(2);
        assertThat(resultadoNao.pesoTotal()).isEqualTo(5);
        assertThat(resultadoNao.quantidadeVotos()).isEqualTo(1);
    }

    @Test
    void finalizarSeExpiradaEncerraVotacaoAtivaComTempoEsgotado() {
        Pauta pautaExpirada = new Pauta(reuniao, "Pauta Expirada", "Descrição");
        Votacao votacaoExpirada = new Votacao(pautaExpirada, TipoResposta.SIM_NAO_ABSTENCAO, Visibilidade.ABERTA, 0);
        pautaExpirada.setVotacao(votacaoExpirada);
        votacaoExpirada.iniciar(); // duração 0s: já nasce expirada

        Votacao resultado = votacaoService.finalizarSeExpirada(votacaoExpirada);

        assertThat(resultado.getStatus()).isEqualTo(StatusVotacao.ENCERRADA);
    }

    @Test
    void finalizarSeExpiradaNaoAlteraVotacaoAindaDentroDoPrazo() {
        Votacao resultado = votacaoService.finalizarSeExpirada(votacao);

        assertThat(resultado.getStatus()).isEqualTo(StatusVotacao.ATIVA);
    }

    @Test
    void finalizarSeExpiradaAceitaVotacaoNulaSemLancarErro() {
        Votacao resultado = votacaoService.finalizarSeExpirada(null);

        assertThat(resultado).isNull();
    }
}
