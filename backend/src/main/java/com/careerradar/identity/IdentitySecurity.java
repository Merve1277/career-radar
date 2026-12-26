package com.careerradar.identity;

import java.util.List;
import java.util.UUID;

import jakarta.servlet.DispatcherType;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.client.OAuth2AuthorizedClient;
import org.springframework.security.oauth2.client.registration.ClientRegistrationRepository;
import org.springframework.security.oauth2.client.web.DefaultOAuth2AuthorizationRequestResolver;
import org.springframework.security.oauth2.client.web.OAuth2AuthorizedClientRepository;
import org.springframework.security.oauth2.client.web.OAuth2AuthorizationRequestCustomizers;
import org.springframework.security.oauth2.core.oidc.user.OidcUser;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;

@Configuration
class IdentitySecurity {
    @Bean
    SecurityFilterChain security(HttpSecurity http, ObjectProvider<ClientRegistrationRepository> clients,
                                 AccountStore accounts) throws Exception {
        var contexts = new HttpSessionSecurityContextRepository();
        http.securityContext(c -> c.securityContextRepository(contexts))
                .requestCache(c -> c.disable())
                .logout(c -> c.disable())
                .sessionManagement(c -> c.sessionFixation(f -> f.changeSessionId()))
                .exceptionHandling(c -> c.authenticationEntryPoint((req, res, ex) -> res.setStatus(401))
                        .accessDeniedHandler((req, res, ex) -> res.setStatus(403)))
                .authorizeHttpRequests(r -> r
                        .dispatcherTypeMatchers(DispatcherType.ERROR).permitAll()
                        .requestMatchers(HttpMethod.GET, "/", "/index.html", "/assets/**", "/favicon.ico",
                                "/dashboard", "/jobs", "/jobs/*", "/sources", "/login", "/account", "/profile", "/saved-jobs", "/applications", "/notifications", "/matches",
                                "/actuator/health/readiness", "/actuator/health/liveness",
                                "/api/v1/session", "/api/v1/auth/login", "/api/v1/dashboard",
                                "/api/v1/monitoring", "/api/v1/jobs", "/api/v1/jobs/*", "/api/v1/source-directory",
                                "/oauth2/authorization/career", "/login/oauth2/code/career").permitAll()
                        .requestMatchers(HttpMethod.GET, "/api/v1/me/notifications", "/api/v1/me/notifications/unread").authenticated()
                        .requestMatchers(HttpMethod.PUT, "/api/v1/me/notifications/preferences",
                                "/api/v1/me/notifications/*/read").authenticated()
                        .requestMatchers(HttpMethod.GET, "/api/v1/me/applications", "/api/v1/me/applications/*",
                                "/api/v1/me/applications/seed/*").authenticated()
                        .requestMatchers(HttpMethod.POST, "/api/v1/me/applications").authenticated()
                        .requestMatchers(HttpMethod.PUT, "/api/v1/me/applications/*").authenticated()
                        .requestMatchers(HttpMethod.PATCH, "/api/v1/me/applications/*/status").authenticated()
                        .requestMatchers(HttpMethod.DELETE, "/api/v1/me/applications/*").authenticated()
                        .requestMatchers(HttpMethod.GET, "/api/v1/me/saved-jobs", "/api/v1/me/saved-jobs/status").authenticated()
                        .requestMatchers(HttpMethod.PUT, "/api/v1/me/saved-jobs/*").authenticated()
                        .requestMatchers(HttpMethod.DELETE, "/api/v1/me/saved-jobs/*").authenticated()
                        .requestMatchers(HttpMethod.GET, "/api/v1/me/matches", "/api/v1/me", "/api/v1/me/profile").authenticated()
                        .requestMatchers(HttpMethod.PUT, "/api/v1/me/profile").authenticated()
                        .requestMatchers(HttpMethod.POST, "/api/v1/auth/logout").authenticated()
                        .anyRequest().denyAll());
        var registrations = clients.getIfAvailable();
        if (registrations != null) {
            var resolver = new DefaultOAuth2AuthorizationRequestResolver(registrations, "/oauth2/authorization");
            resolver.setAuthorizationRequestCustomizer(OAuth2AuthorizationRequestCustomizers.withPkce()
                    .andThen(builder -> builder.additionalParameters(params -> params.put("prompt", "login"))));
            http.oauth2Login(login -> login.loginPage("/login")
                    .authorizationEndpoint(endpoint -> endpoint.authorizationRequestResolver(resolver))
                    .authorizedClientRepository(new DiscardTokens())
                    .failureHandler((req, res, error) -> {
                        req.getSession().invalidate();
                        res.sendRedirect("/login?error=authentication");
                    })
                    .successHandler((req, res, auth) -> {
                        try {
                            var user = (OidcUser) auth.getPrincipal();
                            var token = user.getIdToken();
                            UUID id = accounts.resolve(token.getClaimAsString("iss"), token.getSubject());
                            var context = SecurityContextHolder.createEmptyContext();
                            context.setAuthentication(UsernamePasswordAuthenticationToken.authenticated(
                                    id, null, List.of(new SimpleGrantedAuthority("ROLE_USER"))));
                            SecurityContextHolder.setContext(context);
                            contexts.saveContext(context, req, res);
                        } catch (RuntimeException failure) {
                            SecurityContextHolder.clearContext();
                            req.getSession().invalidate();
                            res.sendRedirect("/login?error=authentication");
                            return;
                        }
                        res.sendRedirect("/account");
                    }));
        }
        return http.build();
    }

    // Login is the only use of the provider. No downstream API or refresh token is needed.
    private static final class DiscardTokens implements OAuth2AuthorizedClientRepository {
        @Override
        public <T extends OAuth2AuthorizedClient> T loadAuthorizedClient(String id, Authentication auth,
                                                                         HttpServletRequest request) {
            return null;
        }

        @Override
        public void saveAuthorizedClient(OAuth2AuthorizedClient client, Authentication auth,
                                         HttpServletRequest request, HttpServletResponse response) {}

        @Override
        public void removeAuthorizedClient(String id, Authentication auth, HttpServletRequest request,
                                           HttpServletResponse response) {}
    }
}
