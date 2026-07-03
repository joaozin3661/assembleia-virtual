package com.av.assembleia.controller;

import com.av.assembleia.model.*;
import com.av.assembleia.repository.*;
import com.av.assembleia.security.AdminAccessGuard;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.text.Normalizer;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

@Controller
@RequestMapping("/admin")
public class AdminController {

    private final CondominioRepository condominioRepository;
    private final ReuniaoRepository reuniaoRepository;
    private final UsuarioRepository usuarioRepository;
    private final UnidadeRepository unidadeRepository;
    private final UnidadeUsuarioRepository unidadeUsuarioRepository;
    private final AdminAccessGuard adminAccessGuard;

    public AdminController(CondominioRepository condominioRepository, ReuniaoRepository reuniaoRepository,
                            UsuarioRepository usuarioRepository, UnidadeRepository unidadeRepository,
                            UnidadeUsuarioRepository unidadeUsuarioRepository, AdminAccessGuard adminAccessGuard) {
        this.condominioRepository = condominioRepository;
        this.reuniaoRepository = reuniaoRepository;
        this.usuarioRepository = usuarioRepository;
        this.unidadeRepository = unidadeRepository;
        this.unidadeUsuarioRepository = unidadeUsuarioRepository;
        this.adminAccessGuard = adminAccessGuard;
    }

    @GetMapping
    public String dashboard(@AuthenticationPrincipal UserDetails userDetails, Model model) {
        List<Condominio> condominios = adminAccessGuard.condominiosDoAdmin(userDetails);
        Set<Long> idsCondominios = condominios.stream().map(Condominio::getId).collect(Collectors.toSet());
        List<Reuniao> reunioes = reuniaoRepository.findAllByOrderByDataHoraDesc().stream()
                .filter(r -> idsCondominios.contains(r.getCondominio().getId()))
                .collect(Collectors.toList());

        model.addAttribute("condominios", condominios);
        model.addAttribute("reunioes", reunioes);
        return "admin-dashboard";
    }

    // ---- Condomínio ----

    @GetMapping("/condominios/novo")
    public String formCondominio() {
        return "admin-condominio-form";
    }

    @PostMapping("/condominios")
    public String salvarCondominio(@RequestParam String nome,
                                    @AuthenticationPrincipal UserDetails userDetails,
                                    RedirectAttributes attributes) {
        Usuario admin = usuarioRepository.findByEmail(userDetails.getUsername())
                .orElseThrow(() -> new RuntimeException("Usuário não encontrado."));

        Condominio condominio = condominioRepository.save(new Condominio(nome));

        // Vincula o administrador ao condomínio recém-criado (com peso 0, não é um morador votante)
        Unidade unidadeAdmin = unidadeRepository.save(new Unidade(condominio, "Administração", 0));
        unidadeUsuarioRepository.save(new UnidadeUsuario(unidadeAdmin, admin));

        attributes.addFlashAttribute("sucesso", "Condomínio cadastrado com sucesso!");
        return "redirect:/admin";
    }

    // ---- Reunião ----

    @GetMapping("/reunioes/novo")
    public String formReuniao(@AuthenticationPrincipal UserDetails userDetails, Model model) {
        model.addAttribute("condominios", adminAccessGuard.condominiosDoAdmin(userDetails));
        return "admin-reuniao-form";
    }

    @PostMapping("/reunioes")
    public String salvarReuniao(@RequestParam Long condominioId,
                                 @RequestParam String titulo,
                                 @RequestParam @org.springframework.format.annotation.DateTimeFormat(iso = org.springframework.format.annotation.DateTimeFormat.ISO.DATE_TIME) LocalDateTime dataHora,
                                 @AuthenticationPrincipal UserDetails userDetails,
                                 RedirectAttributes attributes) {

        Condominio condominio = adminAccessGuard.condominiosDoAdmin(userDetails).stream()
                .filter(c -> c.getId().equals(condominioId))
                .findFirst()
                .orElseThrow(() -> new RuntimeException("Condomínio não encontrado ou sem permissão."));

        String jitsiRoom = slug(titulo) + "-" + UUID.randomUUID().toString().substring(0, 8);
        Reuniao reuniao = new Reuniao(condominio, titulo, dataHora, jitsiRoom);
        reuniao = reuniaoRepository.save(reuniao);

        attributes.addFlashAttribute("sucesso", "Reunião criada com sucesso!");
        return "redirect:/admin/reunioes/" + reuniao.getId();
    }

    @GetMapping("/reunioes/{id}")
    public String detalheReuniao(@PathVariable Long id, @AuthenticationPrincipal UserDetails userDetails, Model model) {
        Reuniao reuniao = reuniaoRepository.findComPautasById(id)
                .orElseThrow(() -> new RuntimeException("Reunião não encontrada."));

        adminAccessGuard.checarAcesso(userDetails, reuniao.getCondominio());

        model.addAttribute("reuniao", reuniao);
        return "admin-reuniao-detalhe";
    }

    private String slug(String texto) {
        String semAcentos = Normalizer.normalize(texto, Normalizer.Form.NFD)
                .replaceAll("\\p{M}", "");
        return semAcentos.toLowerCase()
                .replaceAll("[^a-z0-9]+", "-")
                .replaceAll("(^-|-$)", "");
    }
}
