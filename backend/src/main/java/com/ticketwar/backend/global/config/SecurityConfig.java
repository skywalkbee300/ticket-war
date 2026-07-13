package com.ticketwar.backend.global.config;

import com.ticketwar.backend.global.security.CsrfOriginGuardFilter;
import com.ticketwar.backend.global.security.ProblemDetailAccessDeniedHandler;
import com.ticketwar.backend.global.security.ProblemDetailAuthenticationEntryPoint;
import com.ticketwar.backend.global.security.jwt.JwtAuthenticationFilter;
import com.ticketwar.backend.traffic.config.TrafficGuardProperties;
import com.ticketwar.backend.traffic.filter.TrafficGuardFilter;
import java.util.List;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

@Configuration
@EnableConfigurationProperties({CorsProperties.class, TrafficGuardProperties.class})
public class SecurityConfig {

  private final ProblemDetailAuthenticationEntryPoint authenticationEntryPoint;
  private final ProblemDetailAccessDeniedHandler accessDeniedHandler;
  private final CsrfOriginGuardFilter csrfOriginGuardFilter;
  private final JwtAuthenticationFilter jwtAuthenticationFilter;
  private final TrafficGuardFilter trafficGuardFilter;
  private final CorsProperties corsProperties;

  public SecurityConfig(
      ProblemDetailAuthenticationEntryPoint authenticationEntryPoint,
      ProblemDetailAccessDeniedHandler accessDeniedHandler,
      CsrfOriginGuardFilter csrfOriginGuardFilter,
      JwtAuthenticationFilter jwtAuthenticationFilter,
      TrafficGuardFilter trafficGuardFilter,
      CorsProperties corsProperties) {
    this.authenticationEntryPoint = authenticationEntryPoint;
    this.accessDeniedHandler = accessDeniedHandler;
    this.csrfOriginGuardFilter = csrfOriginGuardFilter;
    this.jwtAuthenticationFilter = jwtAuthenticationFilter;
    this.trafficGuardFilter = trafficGuardFilter;
    this.corsProperties = corsProperties;
  }

  @Bean
  public SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
    http.csrf(AbstractHttpConfigurer::disable)
        .cors(Customizer.withDefaults())
        .httpBasic(AbstractHttpConfigurer::disable)
        .formLogin(AbstractHttpConfigurer::disable)
        .sessionManagement(
            session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
        .exceptionHandling(
            exception ->
                exception
                    .authenticationEntryPoint(authenticationEntryPoint)
                    .accessDeniedHandler(accessDeniedHandler))
        .addFilterBefore(csrfOriginGuardFilter, UsernamePasswordAuthenticationFilter.class)
        .addFilterAfter(jwtAuthenticationFilter, CsrfOriginGuardFilter.class)
        .addFilterAfter(trafficGuardFilter, JwtAuthenticationFilter.class)
        .authorizeHttpRequests(
            auth ->
                auth.requestMatchers(HttpMethod.OPTIONS, "/**")
                    .permitAll()
                    // 인증 없이 접근 가능한 최소 공개 경로입니다.
                    .requestMatchers(
                        "/api/v1/health",
                        "/api/v1/auth/**",
                        "/api/v1/account/password-reset/**",
                        "/api/v1/games/**",
                        "/api/v1/payments/webhook",
                        "/internal/payment-entry/**",
                        "/internal/user-directory/**",
                        "/ws",
                        "/ws/**",
                        "/swagger-ui/**",
                        "/swagger-ui.html",
                        "/v3/api-docs/**",
                        "/error")
                    .permitAll()
                    .anyRequest()
                    .authenticated());

    return http.build();
  }

  @Bean
  public PasswordEncoder passwordEncoder() {
    return new BCryptPasswordEncoder();
  }

  @Bean
  public CorsConfigurationSource corsConfigurationSource() {
    CorsConfiguration config = new CorsConfiguration();
    config.setAllowedOrigins(corsProperties.getAllowedOrigins());
    config.setAllowedMethods(List.of("GET", "POST", "PUT", "PATCH", "DELETE", "OPTIONS"));
    config.setAllowedHeaders(List.of("*"));
    config.setExposedHeaders(List.of("Authorization"));
    config.setAllowCredentials(true);
    config.setMaxAge(3600L);

    UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
    source.registerCorsConfiguration("/**", config);
    return source;
  }
}
