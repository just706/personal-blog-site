package com.just706.blog;

import java.util.Arrays;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.env.Environment;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.crypto.factory.PasswordEncoderFactories;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.client.registration.ClientRegistrationRepository;
import org.springframework.security.oauth2.core.user.OAuth2User;
import org.springframework.security.oauth2.client.authentication.OAuth2AuthenticationToken;
import org.springframework.security.provisioning.InMemoryUserDetailsManager;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.csrf.CookieCsrfTokenRepository;
import org.springframework.security.web.csrf.CsrfTokenRequestAttributeHandler;

@Configuration
public class SecurityConfig {
    @Bean PasswordEncoder encoder() { return PasswordEncoderFactories.createDelegatingPasswordEncoder(); }
    @Bean UserDetailsService users(Environment env, PasswordEncoder encoder,
        @Value("${blog.local-auth-enabled:false}") boolean enabled,
        @Value("${blog.local-password:}") String password) {
        if (enabled && (!Arrays.asList(env.getActiveProfiles()).contains("local") || Arrays.asList(env.getActiveProfiles()).contains("prod")))
            throw new IllegalStateException("Local identity requires the local profile and must not be enabled in production");
        if (enabled && password.length() < 6) throw new IllegalStateException("Local password must contain at least 6 characters");
        return enabled ? new InMemoryUserDetailsManager(User.withUsername("author").password(encoder.encode(password)).roles("LOCAL_AUTHOR").build())
            : new InMemoryUserDetailsManager();
    }
    @Bean SecurityFilterChain security(HttpSecurity http, ObjectProvider<ClientRegistrationRepository> registrations,
        @Value("${blog.github-user-id:}") String githubId,
        @Value("${blog.local-auth-enabled:false}") boolean localEnabled) throws Exception {
        http.authorizeHttpRequests(auth -> auth
            .requestMatchers("/api/admin/**").access((authentication, context) -> {
                var a = authentication.get();
                boolean local = localEnabled && a instanceof UsernamePasswordAuthenticationToken && a.isAuthenticated()
                    && a.getAuthorities().contains(new SimpleGrantedAuthority("ROLE_LOCAL_AUTHOR"));
                boolean oauth = a instanceof OAuth2AuthenticationToken token && "github".equals(token.getAuthorizedClientRegistrationId())
                    && a.isAuthenticated() && a.getPrincipal() instanceof OAuth2User user
                    && !githubId.isBlank() && githubId.equals(String.valueOf(user.getAttribute("id")));
                return new org.springframework.security.authorization.AuthorizationDecision(local || oauth);
            })
            .requestMatchers("/api/articles/**", "/api/projects/**", "/api/media/**", "/api/csrf", "/error", "/oauth2/**", "/login/**").permitAll()
            .anyRequest().denyAll());
        http.csrf(csrf -> csrf.csrfTokenRepository(CookieCsrfTokenRepository.withHttpOnlyFalse())
            .csrfTokenRequestHandler(new CsrfTokenRequestAttributeHandler()));
        http.exceptionHandling(ex -> ex.authenticationEntryPoint((req,res,e) -> res.sendError(HttpStatus.UNAUTHORIZED.value()))
            .accessDeniedHandler((req,res,e) -> res.sendError(HttpStatus.FORBIDDEN.value())));
        if (registrations.getIfAvailable() != null) http.oauth2Login(Customizer.withDefaults());
        if (localEnabled) http.httpBasic(Customizer.withDefaults());
        return http.build();
    }
}
