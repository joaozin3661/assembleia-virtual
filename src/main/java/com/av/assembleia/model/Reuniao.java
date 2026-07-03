package com.av.assembleia.model;

import jakarta.persistence.*;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "reuniao")
public class Reuniao {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "condominio_id", nullable = false)
    private Condominio condominio;

    @Column(nullable = false)
    private String titulo;

    @Column(name = "data_hora", nullable = false)
    private LocalDateTime dataHora;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private StatusReuniao status = StatusReuniao.AGENDADA;

    @Column(name = "jitsi_room", nullable = false, unique = true)
    private String jitsiRoom;

    @OneToMany(mappedBy = "reuniao", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<Pauta> pautas = new ArrayList<>();

    @OneToMany(mappedBy = "reuniao", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<Presenca> presencas = new ArrayList<>();

    @OneToMany(mappedBy = "reuniao", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<Procuracao> procuracoes = new ArrayList<>();

    public Reuniao() {
    }

    public Reuniao(Condominio condominio, String titulo, LocalDateTime dataHora, String jitsiRoom) {
        this.condominio = condominio;
        this.titulo = titulo;
        this.dataHora = dataHora;
        this.jitsiRoom = jitsiRoom;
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

    public String getTitulo() {
        return titulo;
    }

    public void setTitulo(String titulo) {
        this.titulo = titulo;
    }

    public LocalDateTime getDataHora() {
        return dataHora;
    }

    public void setDataHora(LocalDateTime dataHora) {
        this.dataHora = dataHora;
    }

    public StatusReuniao getStatus() {
        return status;
    }

    public void setStatus(StatusReuniao status) {
        this.status = status;
    }

    public String getJitsiRoom() {
        return jitsiRoom;
    }

    public void setJitsiRoom(String jitsiRoom) {
        this.jitsiRoom = jitsiRoom;
    }

    public List<Pauta> getPautas() {
        return pautas;
    }

    public List<Presenca> getPresencas() {
        return presencas;
    }

    public List<Procuracao> getProcuracoes() {
        return procuracoes;
    }
}
