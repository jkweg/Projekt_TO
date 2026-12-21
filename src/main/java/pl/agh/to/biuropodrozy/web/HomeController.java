package pl.agh.to.biuropodrozy.web;

import jakarta.servlet.http.HttpSession;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;
import pl.agh.to.biuropodrozy.access.CurrentUser;

/**
 * Strona startowa prowadzi do pierwszego ekranu użytkownika: biuro do zestawienia umów,
 * księgowość do rozliczeń, wykonawca do listy własnych zamówień.
 */
@Controller
public class HomeController {

    @GetMapping("/")
    public String home(HttpSession session) {
        CurrentUser user = CurrentUser.from(session);
        return switch (user.role()) {
            case AGENCY -> "redirect:/contracts";
            case ACCOUNTING -> "redirect:/accounting";
            case PROVIDER -> "redirect:/providers/" + user.providerId() + "/orders";
        };
    }
}
