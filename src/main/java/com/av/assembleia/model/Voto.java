package com.av.assembleia.model;

import jakarta.persistence.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "voto",
       uniqueConstraints = @UniqueConstraint(columnNames = {"votacao_id", "usuario_id"}))
public class Voto {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "votacao_id", nullable = false, updatable = false)
    private Votacao votacao;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "usuario_id", nullable = false, updatable = false)
    private Usuario usuario;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "opcao_id", nullable = false, updatable = false)
    private OpcaoVoto opcao;

    @Column(name = "peso_aplicado", nullable = false, updatable = false)
    private int pesoAplicado;

    @Column(name = "ip", nullable = false, updatable = false)
    private String ip;

    @Column(name = "user_agent", nullable = false, updatable = false)
    private String userAgent;

    @Column(name = "criado_em", nullable = false, updatable = false)
    private LocalDateTime criadoEm;

    protected Voto() {
    }

    public Voto(Votacao votacao, Usuario usuario, OpcaoVoto opcao,
                int pesoAplicado, String ip, String userAgent) {
        this.votacao = votacao;
        this.usuario = usuario;
        this.opcao = opcao;
        this.pesoAplicado = pesoAplicado;
        this.ip = ip;
        this.userAgent = userAgent;
        this.criadoEm = LocalDateTime.now();
    }

    public Long getId() {
        return id;
    }

    public Votacao getVotacao() {
        return votacao;
    }

    public Usuario getUsuario() {
        return usuario;
    }

    public OpcaoVoto getOpcao() {
        return opcao;
    }

    public int getPesoAplicado() {
        return pesoAplicado;
    }

    public String getIp() {
        return ip;
    }

    public String getUserAgent() {
        return userAgent;
    }

    public LocalDateTime getCriadoEm() {
        return criadoEm;
    }
}
