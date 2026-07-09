package com.av.assembleia.controller;

import com.av.assembleia.model.*;
import com.av.assembleia.repository.*;
import com.av.assembleia.security.AdminAccessGuard;
import com.av.assembleia.service.EmailService;
import com.av.assembleia.service.VotacaoService;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.crypto.password.PasswordEncoder;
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
    private final PasswordEncoder passwordEncoder;
    private final EmailService emailService;
    private final VotacaoService votacaoService;

    public AdminController(CondominioRepository condominioRepository, ReuniaoRepository reuniaoRepository,
                            UsuarioRepository usuarioRepository, UnidadeRepository unidadeRepository,
                            UnidadeUsuarioRepository unidadeUsuarioRepository, AdminAccessGuard adminAccessGuard,
                            PasswordEncoder passwordEncoder, EmailService emailService, VotacaoService votacaoService) {
        this.condominioRepository = condominioRepository;
        this.reuniaoRepository = reuniaoRepository;
        this.usuarioRepository = usuarioRepository;
        this.unidadeRepository = unidadeRepository;
        this.unidadeUsuarioRepository = unidadeUsuarioRepository;
        this.adminAccessGuard = adminAccessGuard;
        this.passwordEncoder = passwordEncoder;
        this.emailService = emailService;
        this.votacaoService = votacaoService;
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

    @GetMapping("/condominios/{id}")
    public String detalheCondominio(@PathVariable Long id, @AuthenticationPrincipal UserDetails userDetails, Model model) {
        Condominio condominio = condominioRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("Condomínio não encontrado."));
        adminAccessGuard.checarAcesso(userDetails, condominio);

        model.addAttribute("condominio", condominio);
        model.addAttribute("unidades", unidadeRepository.findByCondominioIdOrderByIdentificacao(id));
        return "admin-condominio-detalhe";
    }

    // ---- Unidade ----

    @PostMapping("/condominios/{id}/unidades")
    public String salvarUnidade(@PathVariable Long id,
                                 @RequestParam String identificacao,
                                 @RequestParam int peso,
                                 @RequestParam(required = false, defaultValue = "false") boolean inadimplente,
                                 @AuthenticationPrincipal UserDetails userDetails,
                                 RedirectAttributes attributes) {
        Condominio condominio = condominioRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("Condomínio não encontrado."));
        adminAccessGuard.checarAcesso(userDetails, condominio);

        Unidade unidade = new Unidade(condominio, identificacao, peso);
        unidade.setInadimplente(inadimplente);
        unidadeRepository.save(unidade);

        attributes.addFlashAttribute("sucesso", "Unidade cadastrada com sucesso!");
        return "redirect:/admin/condominios/" + id;
    }

    @PostMapping("/condominios/{id}/unidades/{unidadeId}")
    public String editarUnidade(@PathVariable Long id, @PathVariable Long unidadeId,
                                 @RequestParam String identificacao,
                                 @RequestParam int peso,
                                 @RequestParam(required = false, defaultValue = "false") boolean inadimplente,
                                 @AuthenticationPrincipal UserDetails userDetails,
                                 RedirectAttributes attributes) {
        Condominio condominio = condominioRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("Condomínio não encontrado."));
        adminAccessGuard.checarAcesso(userDetails, condominio);

        Unidade unidade = unidadeRepository.findById(unidadeId)
                .orElseThrow(() -> new RuntimeException("Unidade não encontrada."));
        if (!unidade.getCondominio().getId().equals(id)) {
            attributes.addFlashAttribute("erro", "Esta unidade não pertence a este condomínio.");
            return "redirect:/admin/condominios/" + id;
        }

        unidade.setIdentificacao(identificacao);
        unidade.setPeso(peso);
        unidade.setInadimplente(inadimplente);
        unidadeRepository.save(unidade);

        attributes.addFlashAttribute("sucesso", "Unidade atualizada com sucesso!");
        return "redirect:/admin/condominios/" + id;
    }

    // ---- Morador ----

    @PostMapping("/condominios/{id}/moradores")
    public String salvarMorador(@PathVariable Long id,
                                 @RequestParam String nome,
                                 @RequestParam String email,
                                 @RequestParam Long unidadeId,
                                 @RequestParam Papel papel,
                                 @RequestParam String senha,
                                 @AuthenticationPrincipal UserDetails userDetails,
                                 RedirectAttributes attributes) {
        Condominio condominio = condominioRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("Condomínio não encontrado."));
        adminAccessGuard.checarAcesso(userDetails, condominio);

        if (usuarioRepository.existsByEmail(email)) {
            attributes.addFlashAttribute("erro", "Já existe um usuário cadastrado com este e-mail.");
            return "redirect:/admin/condominios/" + id;
        }

        Unidade unidade = unidadeRepository.findById(unidadeId)
                .orElseThrow(() -> new RuntimeException("Unidade não encontrada."));
        if (!unidade.getCondominio().getId().equals(id)) {
            attributes.addFlashAttribute("erro", "Esta unidade não pertence a este condomínio.");
            return "redirect:/admin/condominios/" + id;
        }

        if (senha == null || senha.length() < 6) {
            attributes.addFlashAttribute("erro", "A senha deve ter ao menos 6 caracteres.");
            return "redirect:/admin/condominios/" + id;
        }

        // O admin define a senha diretamente no cadastro (já definitiva — o morador já a conhece).
        // Ainda assim disparamos o e-mail de convite (RF6) com o link de acesso e a senha, e ela
        // aparece na tela como plano B caso o envio falhe (ver EmailService).
        Usuario morador = new Usuario(nome, email, passwordEncoder.encode(senha), papel);
        morador.setSenhaProvisoria(false);
        usuarioRepository.save(morador);

        unidadeUsuarioRepository.save(new UnidadeUsuario(unidade, morador));

        boolean emailEnviado = emailService.enviarConvite(nome, email, senha);
        String mensagem = "Morador cadastrado com sucesso!"
                + (emailEnviado ? " Convite enviado por e-mail." : " Não foi possível enviar o e-mail de convite — repasse os dados manualmente.");
        attributes.addFlashAttribute("sucesso", mensagem);
        return "redirect:/admin/condominios/" + id;
    }

    @PostMapping("/condominios/{id}/moradores/{usuarioId}")
    public String editarMorador(@PathVariable Long id, @PathVariable Long usuarioId,
                                 @RequestParam String nome,
                                 @RequestParam Papel papel,
                                 @AuthenticationPrincipal UserDetails userDetails,
                                 RedirectAttributes attributes) {
        Condominio condominio = condominioRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("Condomínio não encontrado."));
        adminAccessGuard.checarAcesso(userDetails, condominio);

        Usuario usuario = usuarioRepository.findComVinculosById(usuarioId)
                .orElseThrow(() -> new RuntimeException("Morador não encontrado."));
        boolean pertenceAoCondominio = usuario.getVinculos().stream()
                .anyMatch(v -> v.getUnidade().getCondominio().getId().equals(id));
        if (!pertenceAoCondominio) {
            attributes.addFlashAttribute("erro", "Este morador não pertence a este condomínio.");
            return "redirect:/admin/condominios/" + id;
        }

        usuario.setNome(nome);
        usuario.setPapel(papel);
        usuarioRepository.save(usuario);

        attributes.addFlashAttribute("sucesso", "Morador atualizado com sucesso!");
        return "redirect:/admin/condominios/" + id;
    }

    @PostMapping("/condominios/{id}/vinculos/{vinculoId}/excluir")
    public String removerVinculo(@PathVariable Long id, @PathVariable Long vinculoId,
                                  @AuthenticationPrincipal UserDetails userDetails,
                                  RedirectAttributes attributes) {
        Condominio condominio = condominioRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("Condomínio não encontrado."));
        adminAccessGuard.checarAcesso(userDetails, condominio);

        UnidadeUsuario vinculo = unidadeUsuarioRepository.findComUnidadeById(vinculoId)
                .orElseThrow(() -> new RuntimeException("Vínculo não encontrado."));
        if (!vinculo.getUnidade().getCondominio().getId().equals(id)) {
            attributes.addFlashAttribute("erro", "Este vínculo não pertence a este condomínio.");
            return "redirect:/admin/condominios/" + id;
        }

        Usuario adminLogado = usuarioRepository.findByEmail(userDetails.getUsername())
                .orElseThrow(() -> new RuntimeException("Usuário não encontrado."));
        if (vinculo.getUsuario().getId().equals(adminLogado.getId())) {
            attributes.addFlashAttribute("erro", "Você não pode remover o seu próprio vínculo.");
            return "redirect:/admin/condominios/" + id;
        }

        unidadeUsuarioRepository.delete(vinculo);

        attributes.addFlashAttribute("sucesso", "Vínculo removido com sucesso!");
        return "redirect:/admin/condominios/" + id;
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

        // Encerra na hora qualquer votação que já passou do tempo mas ninguém visitou a sala ainda
        // para disparar essa transição (ver VotacaoService.finalizarSeExpirada) — sem isso, o admin
        // veria "ATIVA" (com o botão Interromper) mesmo depois do prazo já ter esgotado de verdade.
        for (Pauta pauta : reuniao.getPautas()) {
            votacaoService.finalizarSeExpirada(pauta.getVotacao());
        }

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
