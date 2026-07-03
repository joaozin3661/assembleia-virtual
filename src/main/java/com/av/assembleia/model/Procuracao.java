package com.av.assembleia.model;

import jakarta.persistence.*;

@Entity
@Table(name = "procuracao",
       uniqueConstraints = @UniqueConstraint(columnNames = {"reuniao_id", "unidade_id"}))
public class Procuracao {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "reuniao_id", nullable = false)
    private Reuniao reuniao;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "unidade_id", nullable = false)
    private Unidade unidade;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "procurador_id", nullable = false)
    private Usuario procurador;


    public Procuracao() {
    }

    public Procuracao(Reuniao reuniao, Unidade unidade, Usuario procurador) {
        this.reuniao = reuniao;
        this.unidade = unidade;
        this.procurador = procurador;

    }

    public Long getId() {
        return id;
    }

    public Reuniao getReuniao() {
        return reuniao;
    }

    public void setReuniao(Reuniao reuniao) {
        this.reuniao = reuniao;
    }

    public Unidade getUnidade() {
        return unidade;
    }

    public void setUnidade(Unidade unidade) {
        this.unidade = unidade;
    }

    public Usuario getProcurador() {
        return procurador;
    }

    public void setProcurador(Usuario procurador) {
        this.procurador = procurador;
    }


}
