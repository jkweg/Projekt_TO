package pl.agh.to.biuropodrozy.access;

import jakarta.servlet.http.HttpSession;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;
import pl.agh.to.biuropodrozy.common.NotFoundException;
import pl.agh.to.biuropodrozy.web.FlashMessages;

/** Przełączanie użytkownika; po zmianie strona startowa zależy od roli (HomeController). */
@Controller
public class UserSwitchController {

    private final UserSwitchService users;

    public UserSwitchController(UserSwitchService users) {
        this.users = users;
    }

    @PostMapping("/session/switch")
    public String switchUser(@RequestParam(required = false) String user, HttpSession session,
                             RedirectAttributes redirect) {
        try {
            CurrentUser current = users.switchTo(session, user);
            FlashMessages.success(redirect, "Pracujesz jako: " + current.label() + ".");
        } catch (IllegalArgumentException | NotFoundException e) {
            FlashMessages.error(redirect, e.getMessage());
        }
        return "redirect:/";
    }
}
