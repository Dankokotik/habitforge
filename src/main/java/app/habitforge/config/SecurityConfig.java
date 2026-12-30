package app.habitforge.config;

import app.habitforge.user.AppUser;
import app.habitforge.user.UserRepository;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.crypto.factory.PasswordEncoderFactories;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.web.filter.OncePerRequestFilter;

@Configuration
class SecurityConfig {

    private static final String CSP = "default-src 'self'; style-src 'self'; style-src-attr 'unsafe-inline'; "
            + "img-src 'self' data:; object-src 'none'; base-uri 'none'; form-action 'self'; frame-ancestors 'none'";

    @Bean
    SecurityFilterChain security(HttpSecurity http, UserRepository users, UserDetailsService userDetails,
                                 LoginThrottle throttle) throws Exception {
        http.authorizeHttpRequests(a -> a
                .requestMatchers("/css/**", "/js/**", "/fonts/**", "/img/**").permitAll()
                .requestMatchers("/login", "/setup", "/join/**", "/error").permitAll()
                .requestMatchers("/settings/people/**").hasRole("ADMIN")
                .anyRequest().authenticated());
        http.formLogin(f -> f.loginPage("/login")
                .successHandler((request, response, authentication) -> {
                    throttle.succeeded(request.getRemoteAddr(), username(request));
                    response.sendRedirect("/");
                })
                .failureHandler((request, response, failure) -> {
                    throttle.failed(request.getRemoteAddr(), username(request));
                    response.sendRedirect("/login?error");
                }));
        http.logout(l -> l.logoutSuccessUrl("/login?bye"));
        http.rememberMe(r -> r.key(users.rememberMeKey()).userDetailsService(userDetails)
                .tokenValiditySeconds(60 * 60 * 24 * 60));
        http.headers(h -> h.contentSecurityPolicy(c -> c.policyDirectives(CSP))
                .referrerPolicy(p -> p.policy(org.springframework.security.web.header.writers
                        .ReferrerPolicyHeaderWriter.ReferrerPolicy.SAME_ORIGIN)));
        http.addFilterBefore(new ThrottleFilter(throttle), UsernamePasswordAuthenticationFilter.class);
        return http.build();
    }

    @Bean
    UserDetailsService userDetailsService(UserRepository users) {
        return name -> users.findByUsername(AppUser.normalize(name))
                .orElseThrow(() -> new UsernameNotFoundException("no such user"));
    }

    @Bean
    PasswordEncoder passwordEncoder() {
        return PasswordEncoderFactories.createDelegatingPasswordEncoder();
    }

    private static String username(HttpServletRequest request) {
        String name = request.getParameter("username");
        return name == null ? "" : AppUser.normalize(name);
    }

    private static final class ThrottleFilter extends OncePerRequestFilter {
        private final LoginThrottle throttle;

        ThrottleFilter(LoginThrottle throttle) {
            this.throttle = throttle;
        }

        @Override
        protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
                throws ServletException, IOException {
            if ("POST".equals(request.getMethod()) && "/login".equals(request.getRequestURI())
                    && throttle.blocked(request.getRemoteAddr(), username(request))) {
                response.sendRedirect("/login?wait");
                return;
            }
            chain.doFilter(request, response);
        }
    }
}
