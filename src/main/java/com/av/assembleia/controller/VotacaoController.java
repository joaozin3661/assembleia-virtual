package com.av.assembleia.controller;

import com.av.assembleia.service.VotacaoService;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
public class VotacaoController {

    private final VotacaoService votacaoService;

    public VotacaoController(VotacaoService votacaoService) {
        this.votacaoService = votacaoService;
    }

    @PostMapping("/votacao/votar")
    public String votar(@RequestParam Long votacaoId,
                         @RequestParam Long opcaoId,
                         @RequestParam Long reuniaoId,
                         @AuthenticationPrincipal UserDetails userDetails,
                         HttpServletRequest request,
                         RedirectAttributes attributes) {

        String ip = request.getRemoteAddr();
        String userAgent = request.getHeader("User-Agent");

        try {
            votacaoService.registrarVoto(votacaoId, opcaoId, userDetails.getUsername(), ip, userAgent);
            attributes.addFlashAttribute("sucesso", "Voto registado com sucesso!");
        } catch (RuntimeException e) {
            attributes.addFlashAttribute("erro", e.getMessage());
        }

        return "redirect:/reuniao/" + reuniaoId;
    }
}
