package com.av.assembleia.repository;
import com.av.assembleia.model.Pauta;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface PautaRepository extends JpaRepository<Pauta, Long> {

    // Sobrescreve o findById padrão: pauta.getReuniao().getCondominio() (usado nos checks de
    // permissão do AdminVotacaoController) precisa desses dados já carregados, senão dispara
    // LazyInitializationException (open-in-view=false). Também traz a votação + opções, usadas
    // para pré-preencher o formulário quando o admin edita uma votação já configurada.
    @Override
    @EntityGraph(attributePaths = {"reuniao", "reuniao.condominio", "votacao", "votacao.opcoes"})
    Optional<Pauta> findById(Long id);
}
