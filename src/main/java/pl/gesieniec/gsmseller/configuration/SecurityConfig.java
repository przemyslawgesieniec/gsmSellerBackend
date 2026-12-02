package pl.gesieniec.gsmseller.configuration;

import org.springframework.security.web.authentication.SimpleUrlAuthenticationFailureHandler;
import pl.gesieniec.gsmseller.eventlog.EndpointFailureRecorder;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.LoginUrlAuthenticationEntryPoint;


@Configuration
@EnableMethodSecurity
@Profile("!no-security")
public class SecurityConfig {

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http, EndpointErrorResponse errors, EndpointFailureRecorder failures) throws Exception {
        http
            .csrf(csrf -> csrf.disable()) //TODO fixme
            .headers(headers -> headers.frameOptions(frame -> frame.disable())) //TODO remove with H2
            .authorizeHttpRequests(auth -> auth
                .requestMatchers(
                    "/login",// endpoint POST logowania
                    "/api/v1/auth/register", // endpoint POST rejestracja
                    "/api/v1/auth/reset-password",
                    "/v2/login.html",
                    "/v2/assets/**",
                    "/login.html",  // strona logowania
                    "/css/**",
                    "/js/**",
                    "/images/**",
                    "/uploads/**",
                    "/api/v1/external/**",
                    "/h2-console/**"
                ).permitAll()
                .requestMatchers("/receipt-edit.html", "/v2/receipt-edit.html", "/api/v1/receipt/*/edit").hasAuthority("ROLE_ADMIN")
                .requestMatchers("/v2/event-log.html", "/api/v1/admin/event-log/**").hasAuthority("ROLE_ADMIN")
                .anyRequest().authenticated()
            )

            .exceptionHandling(exceptions -> exceptions.authenticationEntryPoint((request, response, error) -> {
                if (request.getRequestURI().startsWith("/api/")) {
                    errors.write(request, response, 401, error);
                    return;
                }
                String loginPage = request.getServletPath().startsWith("/v2/") ? "/v2/login.html" : "/login.html";
                new LoginUrlAuthenticationEntryPoint(loginPage).commence(request, response, error);
            }).accessDeniedHandler((request, response, error) -> {
                if (request.getRequestURI().startsWith("/api/")) {
                    errors.write(request, response, 403, error);
                } else {
                    failures.record(request, response, 403, GlobalExceptionHandler.defaultMessage(403), error);
                    response.sendError(403);
                }
            }))
            .formLogin(form -> form
                .loginPage("/login.html")     // wyświetlana strona logowania
                .loginProcessingUrl("/login") // endpoint do POST logowania
                .failureHandler((request, response, error) -> {
                    String username = request.getParameter("username");
                    if ("application/json".equals(request.getHeader("Accept"))) {
                        errors.write(request, response, 401, "Sprawdź login i hasło. Konto musi być aktywne.",
                            error, username == null ? null : () -> username);
                        return;
                    }
                    failures.record(request, response, 401, "Nie udało się zalogować.", error,
                        username == null ? null : () -> username);
                    new SimpleUrlAuthenticationFailureHandler("/login.html?error").onAuthenticationFailure(request, response, error);
                })
                .defaultSuccessUrl("/", true)
                .permitAll()
            )
            .logout(logout -> logout
                .logoutUrl("/logout")
                .logoutSuccessUrl("/login.html")
                .permitAll()
            );

        return http.build();
    }

}
