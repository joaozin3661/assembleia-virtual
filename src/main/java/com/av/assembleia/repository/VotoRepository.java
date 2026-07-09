package com.av.assembleia.repository;
import com.av.assembleia.model.Voto;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface VotoRepository extends JpaRepository<Voto, Long> {
    // Essencial para impedir que a mesma pessoa vote duas vezes na mesma pauta
    boolean existsByVotacaoIdAndUsuarioId(Long votacaoId, Long usuarioId);

    List<Voto> findByVotacaoId(Long votacaoId);

    // Usado no relatório de votação por pauta (lista detalhada, com quem votou e quando)
    @EntityGraph(attributePaths = {"usuario", "opcao"})
    List<Voto> findByVotacaoIdOrderByCriadoEmAsc(Long votacaoId);
}