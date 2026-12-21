package pl.agh.to.biuropodrozy.web;

import jakarta.servlet.http.HttpSession;
import org.springframework.http.HttpStatus;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;
import pl.agh.to.biuropodrozy.access.AccessDeniedException;
import pl.agh.to.biuropodrozy.access.CurrentUserAdvice;
import pl.agh.to.biuropodrozy.common.NotFoundException;

/**
 * Wspólna obsługa błędów widoków: odwołanie do nieistniejącego obiektu (np. usuniętej umowy) kończy się
 * czytelną stroną 404, brak uprawnień roli stroną 403, a zbyt duży plik importu wraca na stronę CSV
 * z komunikatem.
 */
@ControllerAdvice
public class WebExceptionHandler {

    private final CurrentUserAdvice currentUser;

    public WebExceptionHandler(CurrentUserAdvice currentUser) {
        this.currentUser = currentUser;
    }

    @ExceptionHandler(NotFoundException.class)
    @ResponseStatus(HttpStatus.NOT_FOUND)
    public String notFound(NotFoundException exception, Model model, HttpSession session) {
        model.addAttribute("message", exception.getMessage());
        currentUser.addTo(model, session);
        return "error/not-found";
    }

    @ExceptionHandler(AccessDeniedException.class)
    @ResponseStatus(HttpStatus.FORBIDDEN)
    public String forbidden(AccessDeniedException exception, Model model, HttpSession session) {
        model.addAttribute("message", exception.getMessage());
        currentUser.addTo(model, session);
        return "error/forbidden";
    }

    @ExceptionHandler(MaxUploadSizeExceededException.class)
    public String fileTooLarge(RedirectAttributes redirect) {
        FlashMessages.error(redirect, "Plik jest za duży: import przyjmuje pliki CSV do 5 MB.");
        return "redirect:/csv";
    }
}
