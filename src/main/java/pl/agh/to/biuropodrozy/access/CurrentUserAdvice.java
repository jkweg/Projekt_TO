package pl.agh.to.biuropodrozy.access;

import jakarta.servlet.http.HttpSession;
import java.util.List;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ModelAttribute;

/** Udostępnia widokom bieżącego użytkownika i listę użytkowników do przełącznika w nagłówku. */
@ControllerAdvice
public class CurrentUserAdvice {

    private final UserSwitchService users;

    public CurrentUserAdvice(UserSwitchService users) {
        this.users = users;
    }

    @ModelAttribute("currentUser")
    public CurrentUser currentUser(HttpSession session) {
        return CurrentUser.from(session);
    }

    @ModelAttribute("userChoices")
    public List<UserChoice> userChoices() {
        return users.choices();
    }

    /**
     * To samo co powyższe atrybuty, dla stron błędów: metody {@code @ModelAttribute} nie działają
     * dla widoków zwracanych przez obsługę wyjątków, a nagłówek strony potrzebuje przełącznika.
     */
    public void addTo(Model model, HttpSession session) {
        model.addAttribute("currentUser", currentUser(session));
        model.addAttribute("userChoices", userChoices());
    }
}
