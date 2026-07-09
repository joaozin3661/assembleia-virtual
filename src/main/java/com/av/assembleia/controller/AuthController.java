package com.av.assembleia.controller;

import com.av.assembleia.model.Condominio;
import com.av.assembleia.model.Usuario;
import com.av.assembleia.repository.UsuarioRepository;
import jakarta.servlet.http.HttpSession;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;

import java.util.List;
import java.util.stream.Collectors;

@Controller
public class AuthController {

    private final UsuarioRepository usuarioRepository;

    public AuthController(UsuarioRepository usuarioRepository) {
        this.usuarioRepository = usuarioRepository;
    }

    @GetMapping("/login")
    public String login() {
        return "login";
    }

    @GetMapping("/recuperar-senha")
    public String recuperarSenha() {
        return "recuperar-senha";
    }

    @PostMapping("/recuperar-senha")
    public String processarRecuperarSenha(@RequestParam("email") String email, Model model) {
        // Apenas confirma o recebimento sem revelar se o e-mail existe (evita enumeração de
        // contas). Não há envio de e-mail nem geração de token — fluxo intencionalmente simples.
        model.addAttribute("enviado", true);
        return "recuperar-senha";
    }

    @GetMapping("/")
    public String raiz() {
        // Redireciona quem acessa o localhost:8080 direto para o painel
        return "redirect:/painel";
    }
    @GetMapping("/painel")
    public String painel(@AuthenticationPrincipal UserDetails userDetails, HttpSession session, Model model) {
        // 1. Busca o usuário logado com os vínculos preenchidos
        Usuario usuario = usuarioRepository.findComVinculosByEmail(userDetails.getUsername())
                .orElseThrow(() -> new RuntimeException("Usuário não encontrado"));

        // 2. Extrai a lista de condomínios únicos onde o usuário tem unidade
        List<Condominio> condominios = usuario.getVinculos().stream()
                .map(vinculo -> vinculo.getUnidade().getCondominio())
                .distinct()
                .collect(Collectors.toList());

        // 3. Se não tiver nenhum vínculo, pode ser um admin geral ou conta nova
        if (condominios.isEmpty()) {
            return "painel";
        }

        // 4. Se tiver apenas 1 condomínio, coloca direto na sessão e avança
        if (condominios.size() == 1) {
            session.setAttribute("condominioAtivo", condominios.get(0));
            model.addAttribute("condominio", condominios.get(0));
            return "painel";
        }

        // 5. Se já escolheu o condomínio nesta sessão, mantém ele lá
        Condominio condominioAtivo = (Condominio) session.getAttribute("condominioAtivo");
        if (condominioAtivo != null) {
            model.addAttribute("condominio", condominioAtivo);
            return "painel";
        }

        // 6. Caso contrário (múltiplos condomínios e nenhum selecionado), vai para a tela de escolha
        return "redirect:/selecionar-condominio";
    }

    @GetMapping("/selecionar-condominio")
    public String exibirSelecaoCondominio(@AuthenticationPrincipal UserDetails userDetails, Model model) {
        Usuario usuario = usuarioRepository.findComVinculosByEmail(userDetails.getUsername())
                .orElseThrow(() -> new RuntimeException("Usuário não encontrado"));

        // Extrai a lista de condomínios únicos diretamente no Backend
        List<Condominio> condominiosUnicos = usuario.getVinculos().stream()
                .map(v -> v.getUnidade().getCondominio())
                .distinct()
                .collect(Collectors.toList());

        // Envia as duas listas prontas para o HTML
        model.addAttribute("condominios", condominiosUnicos);
        model.addAttribute("vinculos", usuario.getVinculos());

        return "selecionar-condominio";
    }

    @PostMapping("/selecionar-condominio")
    public String processarSelecaoCondominio(@RequestParam("condominioId") Long condominioId,
                                             @AuthenticationPrincipal UserDetails userDetails,
                                             HttpSession session) {

        // A CORREÇÃO ESTÁ AQUI: Usando o método que já traz os vínculos junto!
        Usuario usuario = usuarioRepository.findComVinculosByEmail(userDetails.getUsername())
                .orElseThrow(() -> new RuntimeException("Usuário não encontrado"));

        // Verifica se o usuário realmente pertence ao condomínio selecionado (segurança)
        boolean pertence = usuario.getVinculos().stream()
                .anyMatch(v -> v.getUnidade().getCondominio().getId().equals(condominioId));

        if (pertence) {
            // Busca o condomínio correspondente e joga na sessão ativa
            Condominio condominioSelecionado = usuario.getVinculos().stream()
                    .map(v -> v.getUnidade().getCondominio())
                    .filter(c -> c.getId().equals(condominioId))
                    .findFirst()
                    .orElseThrow();

            session.setAttribute("condominioAtivo", condominioSelecionado);
        }

        return "redirect:/painel";
    }
}