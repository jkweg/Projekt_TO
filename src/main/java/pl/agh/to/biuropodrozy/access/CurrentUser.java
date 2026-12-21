package pl.agh.to.biuropodrozy.access;

import jakarta.servlet.http.HttpSession;
import java.io.Serializable;
import java.util.Objects;
import pl.agh.to.biuropodrozy.provider.ServiceProvider;

/**
 * Użytkownik, w imieniu którego działa przeglądarka: biuro, księgowość albo konkretny wykonawca.
 * Aplikacja nie ma logowania hasłem; użytkownika wybiera się przełącznikiem (zadanie dopuszcza
 * „logowanie lub przełączanie użytkownika”). Wybór jest zapisany w sesji, a bez wyboru obowiązuje biuro,
 * więc aplikacja działa jak w m1.
 *
 * @param role       rola użytkownika
 * @param providerId identyfikator wykonawcy (tylko dla roli {@link UserRole#PROVIDER}, w innych {@code null})
 * @param label      nazwa pokazywana w nagłówku, np. „Wykonawca: LOT”
 */
public record CurrentUser(UserRole role, Long providerId, String label) implements Serializable {

    /** Klucz atrybutu sesji z wybranym użytkownikiem. */
    public static final String SESSION_KEY = "currentUser";

    public CurrentUser {
        Objects.requireNonNull(role, "Rola użytkownika jest wymagana.");
        Objects.requireNonNull(label, "Nazwa użytkownika jest wymagana.");
        if ((role == UserRole.PROVIDER) != (providerId != null)) {
            throw new IllegalArgumentException("Identyfikator wykonawcy ma tylko użytkownik w roli wykonawcy.");
        }
    }

    public static CurrentUser agency() {
        return new CurrentUser(UserRole.AGENCY, null, UserRole.AGENCY.displayName());
    }

    public static CurrentUser accounting() {
        return new CurrentUser(UserRole.ACCOUNTING, null, UserRole.ACCOUNTING.displayName());
    }

    public static CurrentUser provider(ServiceProvider provider) {
        return new CurrentUser(UserRole.PROVIDER, provider.getId(), "Wykonawca: " + provider.getName());
    }

    /** Użytkownik zapisany w sesji; bez wyboru (także bez sesji) jest to biuro podróży. */
    public static CurrentUser from(HttpSession session) {
        if (session != null && session.getAttribute(SESSION_KEY) instanceof CurrentUser user) {
            return user;
        }
        return agency();
    }

    /** Wartość wysyłana przez przełącznik: AGENCY, ACCOUNTING albo PROVIDER:&lt;id&gt;. */
    public String value() {
        return role == UserRole.PROVIDER ? "PROVIDER:" + providerId : role.name();
    }

    public boolean isAgency() {
        return role == UserRole.AGENCY;
    }

    public boolean isAccounting() {
        return role == UserRole.ACCOUNTING;
    }

    public boolean isProvider() {
        return role == UserRole.PROVIDER;
    }
}
