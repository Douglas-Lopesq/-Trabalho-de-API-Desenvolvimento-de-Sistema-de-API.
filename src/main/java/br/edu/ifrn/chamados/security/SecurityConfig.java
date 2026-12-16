package br.edu.ifrn.chamados.security;

import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.config.annotation.authentication.configuration.AuthenticationConfiguration;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;

import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;

@Configuration
@EnableMethodSecurity
public class SecurityConfig {
    private final JwtAuthenticationFilter jwtAuthenticationFilter;

    public SecurityConfig(JwtAuthenticationFilter jwtAuthenticationFilter) {
        this.jwtAuthenticationFilter = jwtAuthenticationFilter;
    }

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
        http.csrf(csrf -> csrf.disable())
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers("/auth/**").permitAll()
                        .requestMatchers(HttpMethod.POST, "/chamados").hasRole("SOLICITANTE")
                        .requestMatchers(HttpMethod.GET, "/chamados", "/chamados/**", "/usuarios/*/chamados")
                        .hasAnyRole("ADMIN", "SOLICITANTE", "TECNICO")
                        .requestMatchers(HttpMethod.PATCH, "/chamados/*/assumir", "/chamados/*/resolver")
                        .hasRole("TECNICO")
                        .requestMatchers(HttpMethod.PATCH, "/chamados/*/cancelar").hasRole("SOLICITANTE")
                        .requestMatchers(HttpMethod.POST, "/chamados/*/interacoes")
                        .hasAnyRole("SOLICITANTE", "TECNICO")
                        .requestMatchers("/setores/**", "/categorias/**", "/usuarios/**")
                        .hasRole("ADMIN")
                        .anyRequest().authenticated())
                .exceptionHandling(exceptions -> exceptions
                        .authenticationEntryPoint((request, response, authException) ->
                                escreverErro(response, HttpServletResponse.SC_UNAUTHORIZED,
                                        "Token ausente ou inválido.", request.getRequestURI()))
                        .accessDeniedHandler((request, response, accessDeniedException) ->
                                escreverErro(response, HttpServletResponse.SC_FORBIDDEN,
                                        "Usuário autenticado sem permissão.", request.getRequestURI())))
                .addFilterBefore(jwtAuthenticationFilter, UsernamePasswordAuthenticationFilter.class);
        return http.build();
    }

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    @Bean
    public AuthenticationManager authenticationManager(AuthenticationConfiguration configuration) throws Exception {
        return configuration.getAuthenticationManager();
    }

    private void escreverErro(jakarta.servlet.http.HttpServletResponse response, int status,
                              String mensagem, String caminho) throws java.io.IOException {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("timestamp", Instant.now().toString());
        body.put("status", status);
        body.put("mensagem", mensagem);
        body.put("caminho", caminho);
        response.setStatus(status);
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        new ObjectMapper().writeValue(response.getOutputStream(), body);
    }
}
