# Assembleia Virtual

Sistema web de reuniões e votações online para condomínios, desenvolvido como projeto acadêmico da disciplina **Segurança em Sistemas** (Bacharelado em Ciência da Computação — UFPI).

Integra videoconferência (Jitsi Meet embutido) e um mecanismo de votação com peso por unidade, voto imutável e trilha de auditoria, em um único ambiente, permitindo a participação remota e segura de moradores, procuradores, convidados e administradores (síndicos).

A especificação completa de requisitos está em [`ERSw.docx`](./ERSw.docx).

## Funcionalidades

- **Gestão de acessos e identidade** — login único, seleção de condomínio (para proprietários com unidades em mais de um condomínio) e delegação de voto a procuradores.
- **Votação** — criação de votações abertas ou fechadas, com tempo configurável, cálculo automático do peso de cada voto (por unidade, descontando inadimplentes) e voto imutável, vinculado a IP e navegador para auditoria.
- **Sala de reunião com vídeo integrado** — videoconferência via Jitsi Meet embutida na mesma tela da votação.
- **Painel administrativo** — cadastro de condomínios, reuniões e pautas (com anexos), configuração de votações e interrupção de votação em andamento mediante justificativa obrigatória. Cada administrador só gerencia os condomínios aos quais está vinculado.

## Stack

- Java 21 · Spring Boot 3.5 (Web, Data JPA, Security, Thymeleaf)
- PostgreSQL
- Thymeleaf + Spring Security Extras
- Jitsi Meet (IFrame/External API, embutido via `<script>`)

## Como rodar localmente

### Pré-requisitos

- JDK 21
- PostgreSQL rodando localmente, com um banco de dados chamado `assembleia`

### Configuração

A senha do PostgreSQL é lida da variável de ambiente `DB_PASSWORD` (não fica no `application.properties`). Defina-a antes de rodar:

```bash
export DB_PASSWORD=sua_senha_aqui   # Linux/macOS/WSL
# ou, no Windows (PowerShell):
$env:DB_PASSWORD = "sua_senha_aqui"
```

No IntelliJ: Run Configuration → Environment variables → `DB_PASSWORD=sua_senha_aqui`.

As demais configurações (`url`, `username=postgres`, porta `5432`, banco `assembleia`) estão em `src/main/resources/application.properties` e podem ser ajustadas conforme seu ambiente.

> `spring.jpa.hibernate.ddl-auto=create` recria o schema do zero a cada inicialização. Um `CommandLineRunner` (`DataSeeder`) popula o banco automaticamente com condomínios, unidades e usuários de teste na primeira execução.

### Executando

```bash
./mvnw spring-boot:run
```

A aplicação sobe em `http://localhost:8080`.

### Usuários de teste (gerados pelo `DataSeeder`)

| Papel    | E-mail                      | Senha      |
|----------|------------------------------|------------|
| Admin    | admin@assembleia.com         | admin123   |
| Morador  | joao.marcelo@teste.com       | senha123   |
| Morador  | inacio@teste.com             | senha123   |

## Estrutura do projeto

```
src/main/java/com/av/assembleia/
├── config/        # Segurança, seed de dados, servir arquivos enviados
├── controller/     # Rotas web (login, painel, sala de reunião, admin)
├── model/          # Entidades JPA (Condominio, Usuario, Reuniao, Votacao...)
├── repository/     # Repositórios Spring Data JPA
├── security/       # UserDetails, controle de acesso do admin
└── service/        # Regras de negócio (cálculo de peso, apuração de votos)
```
