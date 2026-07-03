package com.av.assembleia.model;

import jakarta.persistence.*;

@Entity
@Table(name = "unidade_usuario",
       uniqueConstraints = @UniqueConstraint(columnNames = {"unidade_id", "usuario_id"}))
public class UnidadeUsuario {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "unidade_id", nullable = false)
    private Unidade unidade;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "usuario_id", nullable = false)
    private Usuario usuario;

    public UnidadeUsuario() {
    }

    public UnidadeUsuario(Unidade unidade, Usuario usuario) {
        this.unidade = unidade;
        this.usuario = usuario;
    }

    public Long getId() {
        return id;
    }

    public Unidade getUnidade() {
        return unidade;
    }

    public void setUnidade(Unidade unidade) {
        this.unidade = unidade;
    }

    public Usuario getUsuario() {
        return usuario;
    }

    public void setUsuario(Usuario usuario) {
        this.usuario = usuario;
    }
}
