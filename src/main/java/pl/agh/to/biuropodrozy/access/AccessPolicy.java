package pl.agh.to.biuropodrozy.access;

import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.springframework.stereotype.Component;

/**
 * Prawa dostępu ról do stron aplikacji (m2). Reguły są w jednym miejscu i nie zależą od Springa MVC,
 * więc można je testować na samych ścieżkach:
 * <ul>
 *   <li><b>biuro podróży</b> widzi i zmienia wszystko oprócz rejestru wpłat: wpłaty zapisuje wyłącznie
 *       księgowość (biuro może oglądać rozliczenia);</li>
 *   <li><b>księgowość</b> widzi listę i szczegóły wszystkich umów (tylko odczyt) oraz prowadzi
 *       rozliczenia i rejestr wpłat;</li>
 *   <li><b>wykonawca</b> widzi wyłącznie listę zamówień dotyczących jego usług.</li>
 * </ul>
 * Dla wszystkich dostępne są: strona startowa, przełączanie użytkownika, style i strona błędu.
 */
@Component
public class AccessPolicy {

    private static final Pattern CONTRACT_DETAILS = Pattern.compile("^/contracts/\\d+/?$");
    private static final Pattern PROVIDER_ORDERS = Pattern.compile("^/providers/(\\d+)/orders/?$");

    /**
     * @param user   bieżący użytkownik
     * @param method metoda HTTP żądania (GET, POST...)
     * @param path   ścieżka żądania bez adresu aplikacji, np. {@code /contracts/5}
     */
    public boolean isAllowed(CurrentUser user, String method, String path) {
        if (isOpenToEveryone(method, path)) {
            return true;
        }
        boolean read = isRead(method);
        return switch (user.role()) {
            case AGENCY -> read || !isAccounting(path);
            case ACCOUNTING -> isAccounting(path)
                    || (read && (isContractList(path) || CONTRACT_DETAILS.matcher(path).matches()));
            case PROVIDER -> read && isOwnOrders(user, path);
        };
    }

    /** Komunikat dla użytkownika, któremu odmówiono dostępu. */
    public String denialMessage(CurrentUser user) {
        return switch (user.role()) {
            case AGENCY -> "Rejestr wpłat prowadzi księgowość: przełącz użytkownika na „Księgowość”, "
                    + "aby zaksięgować lub usunąć wpłatę.";
            case ACCOUNTING -> "Księgowość widzi umowy (tylko do odczytu) i prowadzi rozliczenia. "
                    + "Dane umów, osoby, usługi i wykonawców zmienia biuro podróży.";
            case PROVIDER -> "Wykonawca widzi tylko listę zamówień dotyczących własnych usług.";
        };
    }

    private static boolean isOpenToEveryone(String method, String path) {
        if (path.equals("/")) {
            return isRead(method);
        }
        if (path.equals("/session/switch")) {
            return method.equalsIgnoreCase("POST");
        }
        return path.equals("/error") || path.startsWith("/css/");
    }

    private static boolean isRead(String method) {
        String upper = method.toUpperCase(Locale.ROOT);
        return upper.equals("GET") || upper.equals("HEAD");
    }

    private static boolean isAccounting(String path) {
        return path.equals("/accounting") || path.startsWith("/accounting/");
    }

    private static boolean isContractList(String path) {
        return path.equals("/contracts") || path.equals("/contracts/");
    }

    private static boolean isOwnOrders(CurrentUser user, String path) {
        Matcher matcher = PROVIDER_ORDERS.matcher(path);
        return matcher.matches() && matcher.group(1).equals(String.valueOf(user.providerId()));
    }
}
