package cn.shihui;

import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.FilterChain;
import jakarta.servlet.DispatcherType;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import java.io.IOException;
import java.time.Clock;
import java.time.ZoneId;
import java.util.List;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.AnonymousAuthenticationFilter;
import org.springframework.security.web.csrf.CsrfTokenRequestAttributeHandler;
import org.springframework.web.filter.OncePerRequestFilter;

@Configuration
@EnableMethodSecurity
class SecurityConfig {
  @Bean
  Clock clock(@Value("${app.zone}") String zone) {
    return Clock.system(ZoneId.of(zone));
  }

  @Bean
  PasswordEncoder passwordEncoder() {
    return new BCryptPasswordEncoder();
  }

  @Bean
  SecurityFilterChain chain(HttpSecurity http, AuthService auth) throws Exception {
    OncePerRequestFilter sessionAuthentication = new OncePerRequestFilter() {
      @Override
      protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response,
          FilterChain chain) throws ServletException, IOException {
        AuthService.Actor actor = auth.current(request);
        if (actor != null) {
          var authentication = new UsernamePasswordAuthenticationToken(
              actor.id(), null, List.of(new SimpleGrantedAuthority("ROLE_" + actor.role())));
          SecurityContextHolder.getContext().setAuthentication(authentication);
        }
        chain.doFilter(request, response);
      }
    };
    return http.authorizeHttpRequests(a -> a
            .dispatcherTypeMatchers(DispatcherType.ASYNC, DispatcherType.ERROR).permitAll()
            .requestMatchers(HttpMethod.GET, "/api/health", "/api/auth/csrf", "/api/state").permitAll()
            .requestMatchers(HttpMethod.POST, "/api/auth/login", "/api/auth/register", "/api/auth/admin-review").permitAll()
            .requestMatchers(HttpMethod.PUT, "/api/auth/profile").authenticated()
            .requestMatchers("/api/admin/**").hasRole("ADMIN")
            .requestMatchers("/api/seller/**", "/api/applications").hasRole("MERCHANT")
            .requestMatchers("/api/favorites/**").hasRole("CUSTOMER")
            .requestMatchers(HttpMethod.GET, "/api/notifications").authenticated()
            .requestMatchers(HttpMethod.GET, "/api/orders/history").hasAnyRole("CUSTOMER", "MERCHANT")
            .requestMatchers(HttpMethod.POST, "/api/orders", "/api/orders/checkout").hasRole("CUSTOMER")
            .requestMatchers(HttpMethod.POST, "/api/orders/*/verify").hasRole("MERCHANT")
            .requestMatchers(HttpMethod.PUT, "/api/orders/*/status").hasAnyRole("CUSTOMER", "MERCHANT")
            .requestMatchers("/api/events", "/api/auth/logout", "/api/notifications/read").authenticated()
            .anyRequest().denyAll())
        .addFilterBefore(sessionAuthentication, AnonymousAuthenticationFilter.class)
        .csrf(c -> c.csrfTokenRequestHandler(new CsrfTokenRequestAttributeHandler()))
        .formLogin(f -> f.disable())
        .httpBasic(b -> b.disable())
        .logout(l -> l.disable())
        .requestCache(r -> r.disable())
        .exceptionHandling(
            e -> e.authenticationEntryPoint((req, res, ex) -> {
                  res.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
                  res.setContentType(MediaType.APPLICATION_JSON_VALUE);
                  res.setCharacterEncoding("UTF-8");
                  res.getWriter().write("{\"message\":\"请先登录\",\"code\":\"LOGIN_REQUIRED\"}");
                }).accessDeniedHandler(
                    (req, res, ex) -> {
                      res.setStatus(HttpServletResponse.SC_FORBIDDEN);
                      res.setContentType(MediaType.APPLICATION_JSON_VALUE);
                      res.setCharacterEncoding("UTF-8");
                      boolean csrf = ex instanceof org.springframework.security.web.csrf.CsrfException;
                      res.getWriter().write(csrf
                          ? "{\"message\":\"请求校验已过期，请刷新后重试\",\"code\":\"CSRF_INVALID\"}"
                          : "{\"message\":\"没有访问权限\",\"code\":\"FORBIDDEN\"}");
                    }))
        .build();
  }
}
