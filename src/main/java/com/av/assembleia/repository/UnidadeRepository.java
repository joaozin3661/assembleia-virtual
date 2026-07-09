package com.av.assembleia.repository;
import com.av.assembleia.model.Unidade;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface UnidadeRepository extends JpaRepository<Unidade, Long> {

    @EntityGraph(attributePaths = {"vinculos", "vinculos.usuario"})
    List<Unidade> findByCondominioIdOrderByIdentificacao(Long condominioId);
}