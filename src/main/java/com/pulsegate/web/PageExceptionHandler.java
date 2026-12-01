package com.pulsegate.web;

import com.pulsegate.common.NotFoundException;
import com.pulsegate.ticket.TatkalException;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ExceptionHandler;

/** Friendly error page for the web pages (the APIs return JSON instead). */
@ControllerAdvice(basePackages = "com.pulsegate.web")
public class PageExceptionHandler {

    @ExceptionHandler(TatkalException.class)
    public String tatkal(TatkalException e, Model model, HttpServletResponse response) {
        response.setStatus(e.getStatus().value());
        model.addAttribute("message", e.getMessage());
        return "error";
    }

    @ExceptionHandler(NotFoundException.class)
    public String notFound(NotFoundException e, Model model, HttpServletResponse response) {
        response.setStatus(404);
        model.addAttribute("message", e.getMessage());
        return "error";
    }
}
