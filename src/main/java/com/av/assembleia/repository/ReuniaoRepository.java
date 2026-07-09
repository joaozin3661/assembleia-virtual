package com.av.assembleia.repository;

import com.av.assembleia.model.Reuniao;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;

public interface ReuniaoRepository extends JpaRepository<Reuniao, Long> {

    // Avisa o Hibernate para trazer a Reunião + Condomínio + Pautas + Votações (dados escalares:
    // status, tipoResposta, visibilidade, duracaoSeg...). NÃO inclui "pautas.votacao.opcoes" de
    // propósito: fazer JOIN FETCH de duas coleções aninhadas ("pautas" + "...opcoes") na mesma
    // query gera produto cartesiano — cada pauta viria duplicada uma vez por opção de voto da sua
    // votação. Quem precisa das opções de uma votação específica deve buscá-la à parte via
    // VotacaoRepository.findById (que já traz "opcoes" isoladamente, sem esse problema).
    @EntityGraph(attributePaths = {"condominio", "pautas", "pautas.votacao"})
    Optional<Reuniao> findComPautasById(Long id);

    // Sobrescreve o findById padrão: sem isso, reuniao.getCondominio() dispara
    // LazyInitializationException (open-in-view=false) em qualquer controller que
    // busque a reunião "crua" e precise checar o condomínio dela (ex: AdminPautaController).
    @Override
    @EntityGraph(attributePaths = {"condominio"})
    Optional<Reuniao> findById(Long id);

    // Usado no dashboard do admin: evita LazyInitializationException ao ler reuniao.condominio.nome
    @EntityGraph(attributePaths = {"condominio"})
    List<Reuniao> findAllByOrderByDataHoraDesc();

    // Usado na tela "Minhas Reuniões" do morador, filtrando pelo condomínio ativo na sessão
    @EntityGraph(attributePaths = {"condominio"})
    List<Reuniao> findByCondominioIdOrderByDataHoraDesc(Long condominioId);

    // Usado para incluir na tela "Minhas Reuniões" as reuniões onde o usuário é apenas procurador
    @EntityGraph(attributePaths = {"condominio"})
    List<Reuniao> findByIdIn(List<Long> ids);
}