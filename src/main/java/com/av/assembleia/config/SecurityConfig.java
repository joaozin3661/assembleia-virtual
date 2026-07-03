package com.av.assembleia.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.session.HttpSessionEventPublisher;

@Configuration
@EnableWebSecurity
public class SecurityConfig {

    @Bean
    public PasswordEncoder passwordEncoder() {
        // BCrypt: o padrao para hash de senha. Nunca guardamos senha em texto puro.
        return new BCryptPasswordEncoder();
    }

    @Bean
    public SecurityFilterChain filterChain(HttpSecurity http) throws Exception {
        http
            .authorizeHttpRequests(auth -> auth
                // Recursos publicos: paginas estaticas (css/js) e a propria tela de login
                .requestMatchers("/login", "/recuperar-senha", "/css/**", "/js/**", "/images/**").permitAll()
                // Area exclusiva do administrador (sindico)
                .requestMatchers("/admin/**").hasRole("ADMIN")
                // Sala da reuniao e votacao: qualquer usuario autenticado
                .requestMatchers("/reuniao/**", "/votacao/**").authenticated()
                // Qualquer outra rota exige login
                .anyRequest().authenticated()
            )
            .formLogin(form -> form
                .loginPage("/login")
                .defaultSuccessUrl("/painel", true)
                .permitAll()
            )
            .logout(logout -> logout
                .logoutUrl("/logout")
                .logoutSuccessUrl("/login?logout")
                .permitAll()
            )
            // ---- Requisito "Link unico por vez": no maximo 1 sessao ativa por usuario.
            // Se o usuario logar em outro lugar, a sessao antiga e invalidada
            // (maxSessionsPreventsLogin = false -> expira a sessao antiga, deixa o novo login entrar).
            .sessionManagement(session -> session
                .maximumSessions(1)
                .maxSessionsPreventsLogin(false)
            );

        return http.build();
    }

    /**
     * Necessario para que o controle de "maximumSessions" funcione corretamente:
     * o Spring precisa ser avisado quando uma sessao HTTP e destruida (ex: fechar o navegador),
     * senao ele continua contando sessoes mortas como ativas.
     */
    @Bean
    public HttpSessionEventPublisher httpSessionEventPublisher() {
        return new HttpSessionEventPublisher();
    }
}
