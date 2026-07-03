package com.av.assembleia.repository;

import com.av.assembleia.model.Reuniao;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;

public interface ReuniaoRepository extends JpaRepository<Reuniao, Long> {

    // Avisa o Hibernate para trazer a Reunião + Condomínio + Pautas + Votações + Opções
    @EntityGraph(attributePaths = {"condominio", "pautas", "pautas.votacao", "pautas.votacao.opcoes"})
    Optional<Reuniao> findComPautasById(Long id);

    // Usado no dashboard do admin: evita LazyInitializationException ao ler reuniao.condominio.nome
    @EntityGraph(attributePaths = {"condominio"})
    List<Reuniao> findAllByOrderByDataHoraDesc();
}