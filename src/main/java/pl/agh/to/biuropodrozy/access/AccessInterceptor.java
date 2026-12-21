package pl.agh.to.biuropodrozy.access;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;

/** Sprawdza przed każdym żądaniem, czy bieżący użytkownik ma prawo do strony ({@link AccessPolicy}). */
@Component
public class AccessInterceptor implements HandlerInterceptor {

    private final AccessPolicy policy;

    public AccessInterceptor(AccessPolicy policy) {
        this.policy = policy;
    }

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
        CurrentUser user = CurrentUser.from(request.getSession(false));
        String path = request.getRequestURI().substring(request.getContextPath().length());
        if (!policy.isAllowed(user, request.getMethod(), path)) {
            throw new AccessDeniedException(
                    "Użytkownik „" + user.label() + "” nie ma dostępu do tej strony. " + policy.denialMessage(user));
        }
        return true;
    }
}
