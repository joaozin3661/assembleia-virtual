package com.av.assembleia.model;

import jakarta.persistence.*;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

@Entity
@Table(name = "votacao")
public class Votacao {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "pauta_id", nullable = false, unique = true)
    private Pauta pauta;

    @Enumerated(EnumType.STRING)
    @Column(name = "tipo_resposta", nullable = false)
    private TipoResposta tipoResposta;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private Visibilidade visibilidade;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private StatusVotacao status = StatusVotacao.AGUARDANDO;

    @Column(name = "duracao_seg", nullable = false)
    private int duracaoSeg;

    @Column(name = "iniciada_em")
    private LocalDateTime iniciadaEm;

    @Column(name = "motivo_anulacao")
    private String motivoAnulacao;

    @OneToMany(mappedBy = "votacao", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("ordem ASC")
    private Set<OpcaoVoto> opcoes = new LinkedHashSet<>();

    @OneToMany(mappedBy = "votacao", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<Voto> votos = new ArrayList<>();

    public Votacao() {
    }

    public Votacao(Pauta pauta, TipoResposta tipoResposta, Visibilidade visibilidade, int duracaoSeg) {
        this.pauta = pauta;
        this.tipoResposta = tipoResposta;
        this.visibilidade = visibilidade;
        this.duracaoSeg = duracaoSeg;
    }

    public void iniciar() {
        this.iniciadaEm = LocalDateTime.now();
        this.status = StatusVotacao.ATIVA;
    }

    public void anular(String motivo) {
        this.status = StatusVotacao.ANULADA;
        this.motivoAnulacao = motivo;
    }

    @Transient
    public long getSegundosRestantes() {
        if (status != StatusVotacao.ATIVA || iniciadaEm == null) {
            return 0;
        }
        long decorridos = Duration.between(iniciadaEm, LocalDateTime.now()).getSeconds();
        long restantes = duracaoSeg - decorridos;
        return Math.max(restantes, 0);
    }

    @Transient
    public boolean isExpirada() {
        return status == StatusVotacao.ATIVA && getSegundosRestantes() == 0;
    }

    @Transient
    public boolean aceitaVotos() {
        return status == StatusVotacao.ATIVA && getSegundosRestantes() > 0;
    }

    public Long getId() {
        return id;
    }

    public Pauta getPauta() {
        return pauta;
    }

    public void setPauta(Pauta pauta) {
        this.pauta = pauta;
    }

    public TipoResposta getTipoResposta() {
        return tipoResposta;
    }

    public void setTipoResposta(TipoResposta tipoResposta) {
        this.tipoResposta = tipoResposta;
    }

    public Visibilidade getVisibilidade() {
        return visibilidade;
    }

    public void setVisibilidade(Visibilidade visibilidade) {
        this.visibilidade = visibilidade;
    }

    public StatusVotacao getStatus() {
        return status;
    }

    public void setStatus(StatusVotacao status) {
        this.status = status;
    }

    public int getDuracaoSeg() {
        return duracaoSeg;
    }

    public void setDuracaoSeg(int duracaoSeg) {
        this.duracaoSeg = duracaoSeg;
    }

    public LocalDateTime getIniciadaEm() {
        return iniciadaEm;
    }

    public String getMotivoAnulacao() {
        return motivoAnulacao;
    }

    public Set<OpcaoVoto> getOpcoes() {
        return opcoes;
    }

    public List<Voto> getVotos() {
        return votos;
    }
}
