package com.sigoc.sigoc_web.modules.personal.infrastructure.controllers;
import com.sigoc.sigoc_web.support.autorizacion.api.SesionHttp;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
/** La página no contiene datos de personal; las APIs exigen autorización vigente. */
@Controller
public class MarcacionViewController {
    @GetMapping("/marcar-asistencia")
    public String marcar(HttpServletRequest request, Model model) {
        model.addAttribute("csrfToken",SesionHttp.obtenerOCrearCsrfToken(request));
        return "marcar-asistencia";
    }
}
