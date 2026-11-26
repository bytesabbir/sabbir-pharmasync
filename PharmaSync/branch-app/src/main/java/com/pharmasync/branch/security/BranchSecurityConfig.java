package com.pharmasync.branch.security;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.provisioning.InMemoryUserDetailsManager;
import org.springframework.security.web.SecurityFilterChain;

@Configuration
@EnableWebSecurity
public class BranchSecurityConfig {

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    @Bean
    public UserDetailsService branchUserDetailsService(PasswordEncoder encoder) {
        UserDetails pharmacist = User.builder()
                .username("pharmacist")
                .password(encoder.encode("pharma123"))
                .roles("PHARMACIST")
                .build();
        UserDetails cashier = User.builder()
                .username("cashier")
                .password(encoder.encode("cashier123"))
                .roles("CASHIER")
                .build();
        return new InMemoryUserDetailsManager(pharmacist, cashier);
    }

    @Bean
    public SecurityFilterChain branchSecurityFilterChain(HttpSecurity http) throws Exception {
        http
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers("/css/**", "/h2-console/**", "/login").permitAll()
                        .requestMatchers("/api/pos/**", "/api/sync/**").hasAnyRole("PHARMACIST", "CASHIER")
                        .anyRequest().authenticated()
                )
                .formLogin(form -> form
                        .loginPage("/login")
                        .defaultSuccessUrl("/", true)
                        .permitAll()
                )
                .logout(logout -> logout.logoutSuccessUrl("/login?logout"))
                .csrf(csrf -> csrf.ignoringRequestMatchers("/h2-console/**", "/api/**"))
                .headers(headers -> headers.frameOptions(frame -> frame.sameOrigin()));

        return http.build();
    }
}
