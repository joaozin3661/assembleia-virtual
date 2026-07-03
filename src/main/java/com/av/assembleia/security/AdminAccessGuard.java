package com.av.assembleia.security;

import com.av.assembleia.model.Condominio;
import com.av.assembleia.model.Usuario;
import com.av.assembleia.repository.UsuarioRepository;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.stream.Collectors;

/**
 * Restringe as ações do Painel Administrativo aos condomínios aos quais o
 * administrador logado tem vínculo (via Unidade), evitando que um síndico
 * gerencie ou visualize condomínios de terceiros.
 */
@Component
public class AdminAccessGuard {

    private final UsuarioRepository usuarioRepository;

    public AdminAccessGuard(UsuarioRepository usuarioRepository) {
        this.usuarioRepository = usuarioRepository;
    }

    public List<Condominio> condominiosDoAdmin(UserDetails userDetails) {
        Usuario admin = usuarioRepository.findComVinculosByEmail(userDetails.getUsername())
                .orElseThrow(() -> new RuntimeException("Usuário não encontrado."));

        return admin.getVinculos().stream()
                .map(v -> v.getUnidade().getCondominio())
                .distinct()
                .collect(Collectors.toList());
    }

    public void checarAcesso(UserDetails userDetails, Condominio condominio) {
        boolean pertence = condominiosDoAdmin(userDetails).stream()
                .anyMatch(c -> c.getId().equals(condominio.getId()));
        if (!pertence) {
            throw new AccessDeniedException("Sem permissão para acessar este condomínio.");
        }
    }
}
