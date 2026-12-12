package com.school.management.config;

import com.school.management.security.JwtAuthenticationFilter;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.AuthenticationProvider;
import org.springframework.security.authentication.dao.DaoAuthenticationProvider;
import org.springframework.security.config.annotation.authentication.configuration.AuthenticationConfiguration;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;


@Configuration
@EnableWebSecurity
public class SecurityConfig {

    private final JwtAuthenticationFilter jwtAuthenticationFilter;
    private final UserDetailsService userDetailsService;

    public SecurityConfig(JwtAuthenticationFilter jwtAuthenticationFilter, UserDetailsService userDetailsService) {
        this.jwtAuthenticationFilter = jwtAuthenticationFilter;
        this.userDetailsService = userDetailsService;
    }

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http, UrlBasedCorsConfigurationSource corsSource) throws Exception {
        http.csrf(csrf -> csrf.disable())
                .cors(cors -> cors.configurationSource(corsSource))
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers(
                                "/v3/api-docs/**",
                                "/swagger-ui/**",
                                "/swagger-ui.html")
                        .permitAll()
                        .requestMatchers("/api/auth/**").permitAll()
                        .requestMatchers(org.springframework.http.HttpMethod.POST, "/api/demos").permitAll()
                        .requestMatchers("/api/support/**").hasAnyRole("SUPPORT", "MASTER_ADMIN", "SUPER_ADMIN")
                        .requestMatchers("/api/profile/**").authenticated()
                        .requestMatchers(org.springframework.http.HttpMethod.GET, "/api/runtime-config", "/api/health").permitAll()
                        // A support account manages sales enquiries, never school records.
                        .requestMatchers((org.springframework.security.web.util.matcher.RequestMatcher) request -> {
                            var authentication = org.springframework.security.core.context.SecurityContextHolder.getContext().getAuthentication();
                            return authentication != null && authentication.getAuthorities().stream()
                                    .anyMatch(authority -> authority.getAuthority().equals("ROLE_SUPPORT"));
                        }).denyAll()
                        .requestMatchers("/api/chat/ws").permitAll()
                        .requestMatchers("/api/chat/**").authenticated()
                        .requestMatchers(org.springframework.http.HttpMethod.GET, "/api/runtime-config").permitAll()
                        .requestMatchers("/api/admin/runtime-config").hasAnyRole("MASTER_ADMIN", "SUPER_ADMIN")
                        .requestMatchers("/actuator/health").permitAll()
                        .requestMatchers("/api/health").permitAll()

                        // Admin endpoints
                        .requestMatchers("/api/admin/**").hasAnyRole("MASTER_ADMIN", "ADMIN")

                        // Teacher management - admin can manage all, teachers read-only
                        .requestMatchers("/api/teachers/**").hasAnyRole("MASTER_ADMIN", "ADMIN", "PRINCIPAL", "TEACHER")

                        // Student management - admin and teachers can manage, students read-only
                        .requestMatchers("/api/students/**")
                        .hasAnyRole("MASTER_ADMIN", "ADMIN", "PRINCIPAL", "TEACHER", "STUDENT")

                        // Guardian / Parent management
                        .requestMatchers("/api/guardians/**")
                        .hasAnyRole("MASTER_ADMIN", "ADMIN", "PRINCIPAL", "TEACHER", "PARENT")

                        // School operations modules
                        .requestMatchers(org.springframework.http.HttpMethod.GET, "/api/classes/classes", "/api/classes/sections")
                        .hasAnyRole("MASTER_ADMIN", "SUPER_ADMIN", "ADMIN", "PRINCIPAL", "TEACHER", "ACCOUNTANT")
                        .requestMatchers("/api/classes/**").hasAnyRole("MASTER_ADMIN", "ADMIN", "PRINCIPAL", "TEACHER")
                        .requestMatchers("/api/exams/**")
                        .hasAnyRole("MASTER_ADMIN", "ADMIN", "PRINCIPAL", "TEACHER", "STUDENT", "PARENT")
                        .requestMatchers(org.springframework.http.HttpMethod.POST, "/api/fees/payment-types")
                        .hasAnyRole("MASTER_ADMIN", "SUPER_ADMIN", "ADMIN", "PRINCIPAL", "ACCOUNTANT")
                        .requestMatchers("/api/fees/**")
                        .hasAnyRole("MASTER_ADMIN", "SUPER_ADMIN", "ADMIN", "PRINCIPAL", "ACCOUNTANT", "TEACHER", "PARENT")
                        .requestMatchers("/api/attendance/**")
                        .hasAnyRole("MASTER_ADMIN", "ADMIN", "PRINCIPAL", "TEACHER")
                        .requestMatchers("/api/leaves/**")
                        .hasAnyRole("MASTER_ADMIN", "ADMIN", "PRINCIPAL", "TEACHER", "STUDENT", "STAFF")
                        .requestMatchers("/api/certificates/*/pdf", "/api/certificates/*/download").permitAll()
                        .requestMatchers("/api/certificates/**")
                        .hasAnyRole("MASTER_ADMIN", "ADMIN", "PRINCIPAL", "TEACHER", "STUDENT", "PARENT")
                        .requestMatchers("/api/library/**")
                        .hasAnyRole("MASTER_ADMIN", "ADMIN", "PRINCIPAL", "LIBRARIAN", "TEACHER", "STUDENT")
                        .requestMatchers("/api/notices/**").permitAll()
                        .requestMatchers("/api/accounts/**")
                        .hasAnyRole("MASTER_ADMIN", "ADMIN", "PRINCIPAL", "ACCOUNTANT")
                        .requestMatchers("/api/hrm/**").hasAnyRole("MASTER_ADMIN", "ADMIN", "PRINCIPAL")
                        .requestMatchers("/api/staff/**").hasAnyRole("MASTER_ADMIN", "ADMIN", "PRINCIPAL")
                        .requestMatchers("/api/designations/**")
                        .hasAnyRole("MASTER_ADMIN", "ADMIN", "PRINCIPAL", "TEACHER")
                        .requestMatchers(org.springframework.http.HttpMethod.GET, "/api/holidays/**").permitAll()
                        .requestMatchers("/api/holidays/**").hasAnyRole("MASTER_ADMIN", "SUPER_ADMIN", "ADMIN")
                        .requestMatchers("/api/timetable/**")
                        .hasAnyRole("MASTER_ADMIN", "ADMIN", "PRINCIPAL", "TEACHER", "STUDENT", "PARENT")

                        // File storage & downloads
                        .requestMatchers(org.springframework.http.HttpMethod.POST, "/api/files/**").authenticated()
                        .requestMatchers("/api/files/**").permitAll()

                        .requestMatchers("/api/teacher/homework/**")
                        .hasAnyRole("TEACHER", "MASTER_ADMIN", "SUPER_ADMIN", "ADMIN", "PRINCIPAL")

                        // Teacher Curriculum & Notes Management
                        .requestMatchers("/api/teacher/curriculum/**")
                        .hasAnyRole("TEACHER", "MASTER_ADMIN", "SUPER_ADMIN", "ADMIN", "PRINCIPAL")

                        .requestMatchers(org.springframework.http.HttpMethod.POST, "/api/mobile/exams/**")
                        .hasAnyRole("MASTER_ADMIN", "SUPER_ADMIN", "ADMIN", "PRINCIPAL", "TEACHER")
                        .requestMatchers(org.springframework.http.HttpMethod.PATCH, "/api/mobile/leaves/**",
                                "/api/mobile/expenses/**")
                        .hasAnyRole("MASTER_ADMIN", "SUPER_ADMIN", "ADMIN", "PRINCIPAL")
                        .requestMatchers("/api/mobile/expenses/**", "/api/mobile/payroll/**")
                        .hasAnyRole("MASTER_ADMIN", "SUPER_ADMIN", "ADMIN", "PRINCIPAL", "ACCOUNTANT", "STAFF")

                        .requestMatchers("/api/mobile/teacher/**", "/api/mobile/classes/**")
                        .hasAnyRole("MASTER_ADMIN", "SUPER_ADMIN", "ADMIN", "PRINCIPAL", "TEACHER")
                        .requestMatchers("/api/mobile/student/assignments/**")
                        .hasAnyRole("STUDENT", "PARENT")

                        // Mobile App Endpoints: notices and holidays can be viewed by all mobile
                        // clients
                        .requestMatchers("/api/mobile/notices/**").permitAll()
                        .requestMatchers("/api/mobile/holidays/**").permitAll()
                        .requestMatchers("/api/gallery/**").permitAll()
                        .requestMatchers("/api/mobile/gallery/**").permitAll()
                        .requestMatchers("/api/mobile/**").authenticated()

                        // User profile - any authenticated user
                        .requestMatchers("/api/profile/**").authenticated()
                        // Master data - any authenticated user
                        .requestMatchers("/api/master-data").authenticated()

                        // Transport Management module (Admin, Drivers, Parents, Students)
                        .requestMatchers("/api/v1/transport/**").authenticated()

                        .anyRequest().authenticated())
                .exceptionHandling(ex -> ex
                        .authenticationEntryPoint((req, res, e) -> {
                            res.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
                            res.setContentType("application/json");
                            res.getWriter().write("{\"error\":\"Unauthorized - Please login\"}");
                        })
                        .accessDeniedHandler((req, res, e) -> {
                            res.setStatus(HttpServletResponse.SC_FORBIDDEN);
                            res.setContentType("application/json");
                            res.getWriter().write("{\"error\":\"Forbidden - No permission\"}");
                        }))
                .authenticationProvider(authenticationProvider())
                .addFilterBefore(jwtAuthenticationFilter, UsernamePasswordAuthenticationFilter.class);

        return http.build();
    }

    @Bean
    public AuthenticationProvider authenticationProvider() {
        DaoAuthenticationProvider provider = new DaoAuthenticationProvider();
        provider.setUserDetailsService(userDetailsService);
        provider.setPasswordEncoder(passwordEncoder());
        return provider;
    }

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    @Bean
    public AuthenticationManager authenticationManager(AuthenticationConfiguration config) throws Exception {
        return config.getAuthenticationManager();
    }

}
