package com.av.assembleia.controller;

import com.av.assembleia.model.Pauta;
import com.av.assembleia.model.Reuniao;
import com.av.assembleia.repository.PautaRepository;
import com.av.assembleia.repository.ReuniaoRepository;
import com.av.assembleia.security.AdminAccessGuard;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.UUID;

@Controller
@RequestMapping("/admin/reunioes/{reuniaoId}/pautas")
public class AdminPautaController {

    private final PautaRepository pautaRepository;
    private final ReuniaoRepository reuniaoRepository;
    private final AdminAccessGuard adminAccessGuard;

    @Value("${av.upload.dir}")
    private String uploadDir;

    public AdminPautaController(PautaRepository pautaRepository, ReuniaoRepository reuniaoRepository,
                                 AdminAccessGuard adminAccessGuard) {
        this.pautaRepository = pautaRepository;
        this.reuniaoRepository = reuniaoRepository;
        this.adminAccessGuard = adminAccessGuard;
    }

    @GetMapping("/novo")
    public String formPauta(@PathVariable Long reuniaoId, @AuthenticationPrincipal UserDetails userDetails, Model model) {
        Reuniao reuniao = reuniaoRepository.findById(reuniaoId)
                .orElseThrow(() -> new RuntimeException("Reunião não encontrada."));
        adminAccessGuard.checarAcesso(userDetails, reuniao.getCondominio());
        model.addAttribute("reuniao", reuniao);
        return "admin-pauta-form";
    }

    @PostMapping
    public String salvarPauta(@PathVariable Long reuniaoId,
                               @RequestParam String titulo,
                               @RequestParam(required = false) String descricao,
                               @RequestParam(required = false) MultipartFile anexo,
                               @AuthenticationPrincipal UserDetails userDetails,
                               RedirectAttributes attributes) throws IOException {

        if (titulo != null && titulo.length() > 200) {
            titulo = titulo.substring(0, 200);
        }

        Reuniao reuniao = reuniaoRepository.findById(reuniaoId)
                .orElseThrow(() -> new RuntimeException("Reunião não encontrada."));
        adminAccessGuard.checarAcesso(userDetails, reuniao.getCondominio());

        Pauta pauta = new Pauta(reuniao, titulo, descricao);

        if (anexo != null && !anexo.isEmpty()) {
            pauta.setAnexoUrl("/anexos/" + salvarArquivo(anexo));
        }

        pautaRepository.save(pauta);

        attributes.addFlashAttribute("sucesso", "Pauta cadastrada com sucesso!");
        return "redirect:/admin/reunioes/" + reuniaoId;
    }

    private String salvarArquivo(MultipartFile anexo) throws IOException {
        Path dir = Path.of(uploadDir);
        Files.createDirectories(dir);

        String nomeOriginal = anexo.getOriginalFilename() == null ? "arquivo" : anexo.getOriginalFilename();
        String nomeArmazenado = UUID.randomUUID() + "-" + nomeOriginal.replaceAll("[^a-zA-Z0-9._-]", "_");

        try (InputStream in = anexo.getInputStream()) {
            Files.copy(in, dir.resolve(nomeArmazenado), StandardCopyOption.REPLACE_EXISTING);
        }

        return nomeArmazenado;
    }
}
