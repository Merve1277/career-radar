package com.careerradar.identity;

import java.net.URI;
import java.util.UUID;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.security.oauth2.client.registration.ClientRegistrationRepository;
import org.springframework.security.web.authentication.logout.CookieClearingLogoutHandler;
import org.springframework.security.web.authentication.logout.SecurityContextLogoutHandler;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;

@Controller
class IdentityController {
    private final AccountStore accounts;
    private final boolean enabled;

    IdentityController(AccountStore accounts, ObjectProvider<ClientRegistrationRepository> clients) {
        this.accounts = accounts;
        this.enabled = clients.getIfAvailable() != null && clients.getObject().findByRegistrationId("career") != null;
    }

    @GetMapping({"/login", "/account", "/profile", "/saved-jobs", "/applications"})
    String page() {
        return "forward:/index.html";
    }

    record Session(boolean authenticated, boolean loginAvailable, String csrfToken, int timeoutSeconds) {}

    @GetMapping("/api/v1/session")
    ResponseEntity<Session> session(Authentication auth, CsrfToken csrf, HttpSession session) {
        boolean authenticated = auth != null && auth.getPrincipal() instanceof UUID;
        return ResponseEntity.ok().cacheControl(CacheControl.noStore())
                .body(new Session(authenticated, enabled, csrf.getToken(), session.getMaxInactiveInterval()));
    }

    @GetMapping("/api/v1/auth/login")
    ResponseEntity<Void> login() {
        if (!enabled) return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE).build();
        return ResponseEntity.status(HttpStatus.FOUND).location(URI.create("/oauth2/authorization/career"))
                .cacheControl(CacheControl.noStore()).build();
    }

    @GetMapping("/api/v1/me")
    ResponseEntity<AccountStore.Account> current(Authentication auth, HttpServletRequest request, HttpServletResponse response) {
        if (!(auth.getPrincipal() instanceof UUID id)) return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        var account = accounts.current(id);
        if (account.isEmpty()) {
            endSession(request, response, auth);
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).cacheControl(CacheControl.noStore()).build();
        }
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(account.get());
    }

    @PostMapping("/api/v1/auth/logout")
    ResponseEntity<Void> logout(HttpServletRequest request, HttpServletResponse response, Authentication auth) {
        endSession(request, response, auth);
        return ResponseEntity.noContent().cacheControl(CacheControl.noStore()).build();
    }

    private void endSession(HttpServletRequest request, HttpServletResponse response, Authentication auth) {
        new SecurityContextLogoutHandler().logout(request, response, auth);
        new CookieClearingLogoutHandler("CRSESSION").logout(request, response, auth);
    }
}
