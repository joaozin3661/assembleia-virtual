package com.av.assembleia.repository;
import com.av.assembleia.model.UnidadeUsuario;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface UnidadeUsuarioRepository extends JpaRepository<UnidadeUsuario, Long> {

    // Usado para checar a que condomínio o vínculo pertence antes de removê-lo (open-in-view=false)
    @EntityGraph(attributePaths = {"unidade", "unidade.condominio", "usuario"})
    Optional<UnidadeUsuario> findComUnidadeById(Long id);
}