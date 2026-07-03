package com.av.assembleia.model;

import jakarta.persistence.*;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "unidade")
public class Unidade {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "condominio_id", nullable = false)
    private Condominio condominio;

    @Column(nullable = false)
    private String identificacao;

    @Column(nullable = false)
    private int peso = 1;

    @Column(nullable = false)
    private boolean inadimplente = false;

    @OneToMany(mappedBy = "unidade", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<UnidadeUsuario> vinculos = new ArrayList<>();

    public Unidade() {
    }

    public Unidade(Condominio condominio, String identificacao, int peso) {
        this.condominio = condominio;
        this.identificacao = identificacao;
        this.peso = peso;
    }

    public Long getId() {
        return id;
    }

    public Condominio getCondominio() {
        return condominio;
    }

    public void setCondominio(Condominio condominio) {
        this.condominio = condominio;
    }

    public String getIdentificacao() {
        return identificacao;
    }

    public void setIdentificacao(String identificacao) {
        this.identificacao = identificacao;
    }

    public int getPeso() {
        return peso;
    }

    public void setPeso(int peso) {
        this.peso = peso;
    }

    public boolean isInadimplente() {
        return inadimplente;
    }

    public void setInadimplente(boolean inadimplente) {
        this.inadimplente = inadimplente;
    }

    public List<UnidadeUsuario> getVinculos() {
        return vinculos;
    }
}
