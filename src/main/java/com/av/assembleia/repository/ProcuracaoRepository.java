package com.av.assembleia.repository;
import com.av.assembleia.model.Procuracao;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface ProcuracaoRepository extends JpaRepository<Procuracao, Long> {
    List<Procuracao> findByReuniaoIdAndProcuradorId(Long reuniaoId, Long procuradorId);
}