package pl.agh.to.biuropodrozy.web;

import org.springframework.web.servlet.mvc.support.RedirectAttributes;

/** Komunikaty pokazywane jednorazowo po przekierowaniu (wzorzec POST → przekierowanie → GET). */
public final class FlashMessages {

    public static final String SUCCESS = "successMessage";
    public static final String ERROR = "errorMessage";

    private FlashMessages() {
    }

    public static void success(RedirectAttributes redirect, String message) {
        redirect.addFlashAttribute(SUCCESS, message);
    }

    public static void error(RedirectAttributes redirect, String message) {
        redirect.addFlashAttribute(ERROR, message);
    }
}
