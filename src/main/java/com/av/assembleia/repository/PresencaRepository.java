package com.av.assembleia.repository;

import com.av.assembleia.model.Presenca;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface PresencaRepository extends JpaRepository<Presenca, Long> {

    // Usado para saber se o usuário já está "dentro" da sala (para não duplicar entradas)
    // e para localizar o registo a fechar quando ele sai.
    Optional<Presenca> findFirstByReuniaoIdAndUsuarioIdAndSaidaIsNull(Long reuniaoId, Long usuarioId);

    // Lista de presença digital, usada no relatório do administrador.
    @EntityGraph(attributePaths = {"usuario"})
    List<Presenca> findByReuniaoIdOrderByEntradaAsc(Long reuniaoId);
}
