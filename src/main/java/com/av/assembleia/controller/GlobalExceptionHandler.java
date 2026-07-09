package com.av.assembleia.controller;

import org.springframework.http.HttpStatus;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.ResponseStatus;

import java.util.NoSuchElementException;

@ControllerAdvice
public class GlobalExceptionHandler {

    @ExceptionHandler(AccessDeniedException.class)
    @ResponseStatus(HttpStatus.FORBIDDEN)
    public String tratarAcessoNegado(AccessDeniedException ex, Model model) {
        model.addAttribute("codigo", "403");
        model.addAttribute("titulo", "Acesso negado");
        model.addAttribute("mensagem", "Você não tem permissão para acessar este recurso.");
        return "erro";
    }

    @ExceptionHandler({RuntimeException.class, NoSuchElementException.class})
    @ResponseStatus(HttpStatus.NOT_FOUND)
    public String tratarNaoEncontrado(Exception ex, Model model) {
        model.addAttribute("codigo", "404");
        model.addAttribute("titulo", "Não encontrado");
        model.addAttribute("mensagem", ex.getMessage() != null ? ex.getMessage() : "O recurso solicitado não existe.");
        return "erro";
    }

    @ExceptionHandler(Exception.class)
    @ResponseStatus(HttpStatus.INTERNAL_SERVER_ERROR)
    public String tratarErroInesperado(Exception ex, Model model) {
        model.addAttribute("codigo", "500");
        model.addAttribute("titulo", "Erro inesperado");
        model.addAttribute("mensagem", "Ocorreu um erro ao processar sua solicitação. Tente novamente.");
        return "erro";
    }
}
