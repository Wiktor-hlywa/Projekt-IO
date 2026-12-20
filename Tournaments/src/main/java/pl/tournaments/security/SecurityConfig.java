package pl.tournaments.security;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.ProviderManager;
import org.springframework.security.authentication.dao.DaoAuthenticationProvider;
import org.springframework.security.authorization.AuthorizationDecision;
import org.springframework.security.authorization.AuthorizationManager;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.access.intercept.RequestAuthorizationContext;
import org.springframework.security.web.authentication.HttpStatusEntryPoint;
import org.springframework.security.web.authentication.logout.HttpStatusReturningLogoutSuccessHandler;
import org.springframework.security.web.csrf.CookieCsrfTokenRepository;
import org.springframework.security.web.csrf.CsrfTokenRequestAttributeHandler;

@Configuration
@EnableWebSecurity
public class SecurityConfig {
    @Bean
    public SecurityFilterChain chain(HttpSecurity http, TournamentAccess access) throws Exception {
        // organizator turnieju (albo admin)
        AuthorizationManager<RequestAuthorizationContext> manageTournament = (authentication, ctx) ->
                new AuthorizationDecision(access.canManage(authentication.get(), idFrom(ctx, "tournamentId")));
        // organizator turnieju, w ktorym jest mecz (albo admin)
        AuthorizationManager<RequestAuthorizationContext> manageMatch = (authentication, ctx) ->
                new AuthorizationDecision(access.canManageMatch(authentication.get(), idFrom(ctx, "matchId")));
        // admin, organizator, grajacy albo z zaakceptowana prosba
        AuthorizationManager<RequestAuthorizationContext> seeDetails = (authentication, ctx) ->
                new AuthorizationDecision(access.canSeeDetails(authentication.get(), idFrom(ctx, "tournamentId")));

        // CSRF: token lezy w ciasteczku XSRF-TOKEN, front odsyla go w naglowku X-XSRF-TOKEN
        CsrfTokenRequestAttributeHandler csrfHandler = new CsrfTokenRequestAttributeHandler();
        csrfHandler.setCsrfRequestAttributeName(null); // token od razu przy kazdym zapytaniu, zeby ciasteczko bylo juz na stronie logowania

        http.csrf(csrf -> csrf
                        .csrfTokenRepository(CookieCsrfTokenRepository.withHttpOnlyFalse())
                        .csrfTokenRequestHandler(csrfHandler))
                .authorizeHttpRequests(auth -> auth
                        // strona bledu i statyczne pliki frontendu - dostepne bez logowania
                        .requestMatchers("/error").permitAll()
                        .requestMatchers(HttpMethod.GET, "/", "/index.html", "/app.html", "/css/**", "/js/**", "/img/**").permitAll()

                        // logowanie i rejestracja
                        .requestMatchers(HttpMethod.POST, "/api/auth/login", "/api/users").permitAll()

                        // uzytkownicy
                        .requestMatchers(HttpMethod.PATCH, "/api/users/*/role").hasRole("ADMIN")
                        .requestMatchers(HttpMethod.PUT, "/api/users/me/password").authenticated()   // wlasne haslo - przed regula admina!
                        .requestMatchers(HttpMethod.PUT, "/api/users/*/password").hasRole("ADMIN")
                        .requestMatchers(HttpMethod.DELETE, "/api/users/me").authenticated()       // wlasne konto - przed regula admina!
                        .requestMatchers(HttpMethod.DELETE, "/api/users/*").hasRole("ADMIN")

                        // druzyny - zakladanie i zmiana skladu tylko PLAYER_ORGANIZER (obserwator tylko oglada)
                        .requestMatchers(HttpMethod.POST, "/api/teams/**").hasRole("PLAYER_ORGANIZER")
                        .requestMatchers(HttpMethod.DELETE, "/api/teams/**").hasRole("PLAYER_ORGANIZER")
                        .requestMatchers(HttpMethod.POST, "/api/tournaments/*/participants/teams")
                                .hasAnyRole("PLAYER_ORGANIZER", "ADMIN")

                        // prosba o wglad w szczegoly turnieju
                        .requestMatchers(HttpMethod.POST, "/api/tournaments/*/access-requests").hasAnyRole("PLAYER_ORGANIZER", "OBSERVER")

                        // prosby o zapis do turnieju
                        .requestMatchers(HttpMethod.POST, "/api/tournaments/*/registration-requests").hasRole("PLAYER_ORGANIZER")
                        .requestMatchers(HttpMethod.GET, "/api/registration-requests/mine").authenticated()
                        .requestMatchers(HttpMethod.POST, "/api/registration-requests/*/accept",
                                "/api/registration-requests/*/reject").authenticated()
                        .requestMatchers(HttpMethod.GET, "/api/tournaments/{tournamentId}/registration-requests")
                                .access(manageTournament)

                        // szczegoly turnieju (drabinka, uczestnicy, wyniki)
                        .requestMatchers(HttpMethod.GET, "/api/tournaments/{tournamentId}/bracket").access(seeDetails)
                        .requestMatchers(HttpMethod.GET, "/api/tournaments/{tournamentId}/participants").access(seeDetails)

                        // zapis / wypis samego siebie i zapis druzyny - tylko PLAYER_ORGANIZER
                        .requestMatchers("/api/tournaments/*/participants/me").hasRole("PLAYER_ORGANIZER")

                        // tworzenie turnieju
                        .requestMatchers(HttpMethod.POST, "/api/tournaments").hasAnyRole("PLAYER_ORGANIZER", "ADMIN")

                        // zarzadzanie turniejem - tylko jego organizator (albo admin)
                        .requestMatchers(HttpMethod.POST, "/api/tournaments/{tournamentId}/open-registration").access(manageTournament)
                        .requestMatchers(HttpMethod.POST, "/api/tournaments/{tournamentId}/start").access(manageTournament)
                        .requestMatchers(HttpMethod.POST, "/api/tournaments/{tournamentId}/generate-bracket").access(manageTournament)
                        .requestMatchers(HttpMethod.POST, "/api/tournaments/{tournamentId}/participants/players").access(manageTournament)
                        .requestMatchers(HttpMethod.DELETE, "/api/tournaments/{tournamentId}/participants/{userId}").access(manageTournament)
                        .requestMatchers(HttpMethod.DELETE, "/api/tournaments/{tournamentId}").access(manageTournament)

                        // wyniki meczow - tylko organizator turnieju (albo admin)
                        .requestMatchers(HttpMethod.POST, "/api/matches/{matchId}/result").access(manageMatch)

                        // cala reszta - tylko po zalogowaniu
                        .anyRequest().authenticated()
                )

                .exceptionHandling(ex -> ex
                        .authenticationEntryPoint(new HttpStatusEntryPoint(HttpStatus.UNAUTHORIZED))
                ).logout(logout -> logout
                        .logoutUrl("/api/auth/logout")
                        .logoutSuccessHandler(new HttpStatusReturningLogoutSuccessHandler())
                );

        return http.build();
    }
    @Bean
    public AuthenticationManager authenticationManager(UserDetailsService userDetailsService,
                                                       PasswordEncoder passwordEncoder) {
        DaoAuthenticationProvider provider = new DaoAuthenticationProvider(userDetailsService);
        provider.setPasswordEncoder(passwordEncoder);
        return new ProviderManager(provider);
    }

    // id ze sciezki, np. /api/tournaments/{tournamentId}/... ; null gdy to nie liczba
    private static Long idFrom(RequestAuthorizationContext ctx, String name) {
        try {
            return Long.valueOf(ctx.getVariables().get(name));
        } catch (NumberFormatException e) {
            return null;
        }
    }


}
