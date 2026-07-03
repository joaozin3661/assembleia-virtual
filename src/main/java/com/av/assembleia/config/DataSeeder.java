package com.av.assembleia.config;

import com.av.assembleia.model.*;
import com.av.assembleia.repository.*;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.time.LocalDateTime;

@Configuration
public class DataSeeder {

    @Bean
    public CommandLineRunner seedData(
            UsuarioRepository usuarioRepository,
            CondominioRepository condominioRepository,
            UnidadeRepository unidadeRepository,
            UnidadeUsuarioRepository vinculoRepository,
            ReuniaoRepository reuniaoRepository,
            PasswordEncoder encoder) {

        return args -> {
            // Verifica se o banco está vazio olhando pelo admin
            String emailAdmin = "admin@assembleia.com";
            if (!usuarioRepository.existsByEmail(emailAdmin)) {

                System.out.println("Gerando o universo de dados (Condomínios e Reuniões)...");

                // 1. Cria os Condomínios ÚNICOS
                Condominio c1 = condominioRepository.save(new Condominio("Residencial das Flores"));
                Condominio c2 = condominioRepository.save(new Condominio("Condomínio Lago Azul"));

                // 2. Cria a Reunião ÚNICA para o Residencial das Flores
                Reuniao reuniao = new Reuniao(c1, "Assembleia Ordinária 06/2026", LocalDateTime.now().plusDays(5), "sala-jitsi-flores-123");

                Pauta pauta = new Pauta(reuniao, "Aprovar contratação de empresa de jardinagem?", "Discussão sobre o orçamento de R$ 2.000 mensais para manutenção do jardim.");
                Votacao votacao = new Votacao(pauta, TipoResposta.SIM_NAO_ABSTENCAO, Visibilidade.ABERTA, 120);
                votacao.iniciar(); // ATIVA

                votacao.getOpcoes().add(new OpcaoVoto(votacao, "Sim, aprovar o orçamento", 1));
                votacao.getOpcoes().add(new OpcaoVoto(votacao, "Não, buscar opções mais baratas", 2));
                votacao.getOpcoes().add(new OpcaoVoto(votacao, "Abster-me da decisão", 3));

                pauta.setVotacao(votacao);
                reuniao.getPautas().add(pauta);
                reuniaoRepository.save(reuniao); // Salva a reunião com tudo dentro

                // 3. Cria as Unidades
                Unidade apto101 = unidadeRepository.save(new Unidade(c1, "Apto 101", 1));
                Unidade apto102 = unidadeRepository.save(new Unidade(c1, "Apto 102", 1));
                Unidade apto103 = unidadeRepository.save(new Unidade(c1, "Apto 103", 1)); // Para o Inácio
                Unidade lote22 = unidadeRepository.save(new Unidade(c2, "Lote 22", 1));

                // ====================================================================
                // 4. CRIAÇÃO DOS UTILIZADORES E SEUS VÍNCULOS
                // ====================================================================
                System.out.println("Gerando utilizadores...");

                // ADMIN1
                Usuario admin = new Usuario("Administrador", emailAdmin, encoder.encode("admin123"), Papel.ADMIN);
                usuarioRepository.save(admin);
                vinculoRepository.save(new UnidadeUsuario(apto102, admin));
                System.out.println("-> Admin criado: " + emailAdmin);

                // JOÃO MARCELO
                String emailJoao = "joao.marcelo@teste.com";
                Usuario joao = new Usuario("João Marcelo", emailJoao, encoder.encode("senha123"), Papel.MORADOR);
                usuarioRepository.save(joao);
                vinculoRepository.save(new UnidadeUsuario(apto101, joao));
                vinculoRepository.save(new UnidadeUsuario(lote22, joao));
                System.out.println("-> João criado: " + emailJoao);

                // ANTÓNIO INÁCIO
                String emailInacio = "inacio@teste.com";
                Usuario inacio = new Usuario("António Inácio", emailInacio, encoder.encode("senha123"), Papel.MORADOR);
                usuarioRepository.save(inacio);
                vinculoRepository.save(new UnidadeUsuario(apto103, inacio));
                System.out.println("-> Inácio criado: " + emailInacio);

                System.out.println("✅ Banco de dados populado com sucesso!");
            }
        };
    }
}