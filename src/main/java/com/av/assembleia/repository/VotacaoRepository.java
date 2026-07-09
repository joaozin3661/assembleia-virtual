package com.av.assembleia.repository;
import com.av.assembleia.model.StatusVotacao;
import com.av.assembleia.model.Votacao;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface VotacaoRepository extends JpaRepository<Votacao, Long> {

    // Sobrescreve o findById padrão: votacao.getPauta().getReuniao().getCondominio() (usado nos
    // checks de permissão do AdminVotacaoController) precisa desses dados já carregados, senão
    // dispara LazyInitializationException (open-in-view=false). Inclui "opcoes" porque esta é a
    // busca "sob demanda" de UMA votação específica — sem o risco de duplicação que existiria se
    // isso fosse combinado com a coleção "pautas" de ReuniaoRepository (ver comentário lá).
    @Override
    @EntityGraph(attributePaths = {"pauta", "pauta.reuniao", "pauta.reuniao.condominio", "opcoes"})
    Optional<Votacao> findById(Long id);

    // Garante no máximo uma votação ATIVA por vez dentro da mesma reunião.
    boolean existsByPautaReuniaoIdAndStatus(Long reuniaoId, StatusVotacao status);
}