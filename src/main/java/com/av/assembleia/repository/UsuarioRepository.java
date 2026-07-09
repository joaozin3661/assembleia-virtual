package com.av.assembleia.repository;

import com.av.assembleia.model.Usuario;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.EntityGraph;
import java.util.Optional;

public interface UsuarioRepository extends JpaRepository<Usuario, Long> {

    Optional<Usuario> findByEmail(String email);

    boolean existsByEmail(String email);

    @EntityGraph(attributePaths = {"vinculos", "vinculos.unidade", "vinculos.unidade.condominio"})
    Optional<Usuario> findComVinculosByEmail(String email);

    // Usado na edição de morador: precisa checar a que condomínio(s) ele está vinculado
    @EntityGraph(attributePaths = {"vinculos", "vinculos.unidade", "vinculos.unidade.condominio"})
    Optional<Usuario> findComVinculosById(Long id);

}
