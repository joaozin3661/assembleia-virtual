package com.av.assembleia.repository;
import com.av.assembleia.model.Procuracao;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface ProcuracaoRepository extends JpaRepository<Procuracao, Long> {
    List<Procuracao> findByReuniaoIdAndProcuradorId(Long reuniaoId, Long procuradorId);
    List<Procuracao> findByProcuradorId(Long procuradorId);

    // Usado no relatório: precisa de unidade e procurador já carregados (open-in-view=false)
    @EntityGraph(attributePaths = {"unidade", "procurador"})
    List<Procuracao> findByReuniaoId(Long reuniaoId);
}