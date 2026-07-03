package com.av.assembleia.model;

import jakarta.persistence.*;

@Entity
@Table(name = "opcao_voto")
public class OpcaoVoto {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "votacao_id", nullable = false)
    private Votacao votacao;

    @Column(nullable = false)
    private String texto;

    @Column(nullable = false)
    private int ordem;

    public OpcaoVoto() {
    }

    public OpcaoVoto(Votacao votacao, String texto, int ordem) {
        this.votacao = votacao;
        this.texto = texto;
        this.ordem = ordem;
    }

    public Long getId() {
        return id;
    }

    public Votacao getVotacao() {
        return votacao;
    }

    public void setVotacao(Votacao votacao) {
        this.votacao = votacao;
    }

    public String getTexto() {
        return texto;
    }

    public void setTexto(String texto) {
        this.texto = texto;
    }

    public int getOrdem() {
        return ordem;
    }

    public void setOrdem(int ordem) {
        this.ordem = ordem;
    }
}
