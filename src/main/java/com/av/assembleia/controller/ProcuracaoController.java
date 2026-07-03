package com.av.assembleia.controller;

import com.av.assembleia.model.*;
import com.av.assembleia.repository.*;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
@RequestMapping("/procuradores")
public class ProcuracaoController {

    private final ProcuracaoRepository procuracaoRepository;
    private final UsuarioRepository usuarioRepository;
    private final ReuniaoRepository reuniaoRepository;
    private final UnidadeRepository unidadeRepository;

    public ProcuracaoController(ProcuracaoRepository procuracaoRepository, UsuarioRepository usuarioRepository,
                                ReuniaoRepository reuniaoRepository, UnidadeRepository unidadeRepository) {
        this.procuracaoRepository = procuracaoRepository;
        this.usuarioRepository = usuarioRepository;
        this.reuniaoRepository = reuniaoRepository;
        this.unidadeRepository = unidadeRepository;
    }

    @GetMapping("/novo")
    public String exibirFormulario(@AuthenticationPrincipal UserDetails userDetails, Model model) {
        Usuario usuario = usuarioRepository.findComVinculosByEmail(userDetails.getUsername())
                .orElseThrow(() -> new RuntimeException("Usuário não encontrado"));

        // Envia as unidades do usuário e todas as reuniões ativas/agendadas
        model.addAttribute("vinculos", usuario.getVinculos());
        model.addAttribute("reunioes", reuniaoRepository.findAll());

        return "gestao-procuradores";
    }

    @PostMapping("/delegar")
    public String delegarVoto(@RequestParam("unidadeId") Long unidadeId,
                              @RequestParam("reuniaoId") Long reuniaoId,
                              @RequestParam("emailProcurador") String emailProcurador,
                              RedirectAttributes attributes) {

        Usuario procurador = usuarioRepository.findByEmail(emailProcurador).orElse(null);
        if (procurador == null) {
            attributes.addFlashAttribute("erro", "Procurador não encontrado com este e-mail.");
            return "redirect:/procuradores/novo";
        }

        Reuniao reuniao = reuniaoRepository.findById(reuniaoId).orElseThrow();
        Unidade unidade = unidadeRepository.findById(unidadeId).orElseThrow();

        // O construtor agora só recebe as entidades
        Procuracao procuracao = new Procuracao(reuniao, unidade, procurador);
        procuracaoRepository.save(procuracao);

        attributes.addFlashAttribute("sucesso", "Poder de voto delegado com sucesso!");
        return "redirect:/procuradores/novo";
    }
}