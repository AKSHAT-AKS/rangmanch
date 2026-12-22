package com.rangmanch.account;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.HttpStatusEntryPoint;
import org.springframework.http.HttpStatus;

/** Opt-in until HTTP integration tests and deployment configuration are reviewed. */
@Configuration(proxyBeanMethods = false)
@Profile("account-http")
@EnableWebSecurity
class AccountHttpSecurity {
    @Bean
    @Order(1)
    SecurityFilterChain accountChain(HttpSecurity http, AccountLoginGate gate) throws Exception {
        return http.securityMatcher("/account", "/account/**")
            .authenticationProvider(new AccountAuthenticationProvider(gate))
            .authorizeHttpRequests(auth -> auth
                .requestMatchers(HttpMethod.GET, "/account/csrf").permitAll()
                .requestMatchers(HttpMethod.POST, "/account/login").permitAll()
                .requestMatchers(HttpMethod.GET, "/account/me", "/account/watchlist").hasRole("ACCOUNT")
                .requestMatchers(HttpMethod.PUT, "/account/watchlist/{titleId}").hasRole("ACCOUNT")
                .requestMatchers(HttpMethod.DELETE, "/account/watchlist/{titleId}").hasRole("ACCOUNT")
                .anyRequest().denyAll())
            .csrf(Customizer.withDefaults())
            .requestCache(cache -> cache.disable())
            .sessionManagement(session -> session.sessionFixation(fixation -> fixation.changeSessionId()))
            .exceptionHandling(errors -> errors.authenticationEntryPoint(
                new HttpStatusEntryPoint(HttpStatus.UNAUTHORIZED)))
            .formLogin(form -> form.loginPage("/account/login")
                .loginProcessingUrl("/account/login")
                .successHandler((request, response, authentication) -> response.setStatus(204))
                .failureHandler((request, response, exception) -> response.setStatus(401)))
            .logout(logout -> logout.logoutUrl("/account/logout")
                .logoutSuccessHandler((request, response, authentication) -> response.setStatus(204)))
            .build();
    }

    // Preserve existing demo behavior outside the account namespace.
    @Bean
    @Order(2)
    SecurityFilterChain demoChain(HttpSecurity http) throws Exception {
        return http.authorizeHttpRequests(auth -> auth.anyRequest().permitAll())
            .csrf(csrf -> csrf.disable())
            .requestCache(cache -> cache.disable())
            .logout(logout -> logout.disable())
            .build();
    }
}
