package pl.agh.to.biuropodrozy.access;

import jakarta.servlet.http.HttpSession;
import java.util.ArrayList;
import java.util.List;
import org.springframework.stereotype.Service;
import pl.agh.to.biuropodrozy.provider.ServiceProviderService;

/**
 * Wybór użytkownika (przełączanie użytkownika w zastępstwie logowania): lista dostępnych użytkowników
 * oraz zapis wyboru w sesji.
 */
@Service
public class UserSwitchService {

    private static final String PROVIDER_PREFIX = "PROVIDER:";

    private final ServiceProviderService providers;

    public UserSwitchService(ServiceProviderService providers) {
        this.providers = providers;
    }

    /** Biuro, księgowość i po jednym użytkowniku na każdego wykonawcę. */
    public List<UserChoice> choices() {
        List<UserChoice> choices = new ArrayList<>();
        choices.add(new UserChoice(CurrentUser.agency().value(), CurrentUser.agency().label()));
        choices.add(new UserChoice(CurrentUser.accounting().value(), CurrentUser.accounting().label()));
        providers.findAll().forEach(provider -> {
            CurrentUser user = CurrentUser.provider(provider);
            choices.add(new UserChoice(user.value(), user.label()));
        });
        return choices;
    }

    /**
     * Zapisuje w sesji użytkownika wskazanego wartością z przełącznika (AGENCY, ACCOUNTING, PROVIDER:id).
     *
     * @throws IllegalArgumentException gdy wartość jest nieznana
     * @throws pl.agh.to.biuropodrozy.common.NotFoundException gdy wykonawca nie istnieje
     */
    public CurrentUser switchTo(HttpSession session, String choice) {
        CurrentUser user = resolve(choice);
        session.setAttribute(CurrentUser.SESSION_KEY, user);
        return user;
    }

    CurrentUser resolve(String choice) {
        if (choice == null || choice.isBlank()) {
            throw new IllegalArgumentException("Wybierz użytkownika z listy.");
        }
        String value = choice.strip();
        if (value.equals(UserRole.AGENCY.name())) {
            return CurrentUser.agency();
        }
        if (value.equals(UserRole.ACCOUNTING.name())) {
            return CurrentUser.accounting();
        }
        if (value.startsWith(PROVIDER_PREFIX)) {
            try {
                return CurrentUser.provider(providers.get(Long.valueOf(value.substring(PROVIDER_PREFIX.length()))));
            } catch (NumberFormatException e) {
                throw unknown(value);
            }
        }
        throw unknown(value);
    }

    private static IllegalArgumentException unknown(String value) {
        return new IllegalArgumentException("Nieznany użytkownik „" + value + "”. Wybierz użytkownika z listy.");
    }
}
