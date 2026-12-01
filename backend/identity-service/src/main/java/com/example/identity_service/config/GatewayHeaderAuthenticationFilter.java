
package com.example.identity_service.config;

import com.example.identity_service.entity.AppUser;
import com.example.identity_service.service.CustomUserDetailsService;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.authentication.WebAuthenticationDetailsSource;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;

@Component
public class GatewayHeaderAuthenticationFilter extends OncePerRequestFilter {

    private static final Logger log =
            LoggerFactory.getLogger(GatewayHeaderAuthenticationFilter.class);

    private final CustomUserDetailsService userDetailsService;

    public GatewayHeaderAuthenticationFilter(
            CustomUserDetailsService userDetailsService) {
        this.userDetailsService = userDetailsService;
    }

    @Override
    protected void doFilterInternal(
            HttpServletRequest request,
            HttpServletResponse response,
            FilterChain filterChain
    ) throws ServletException, IOException {

        String uri = request.getRequestURI();
        String servletPath = request.getServletPath();

        String email = request.getHeader("X-Authenticated-User-Email");
        String userId = request.getHeader("X-Authenticated-User-Id");

        log.info("========== GATEWAY AUTH FILTER: BEFORE ==========");
        log.info("Request URI       : {}", uri);
        log.info("Servlet Path      : {}", servletPath);
        log.info("HTTP Method       : {}", request.getMethod());
        log.info("Context Path      : {}", request.getContextPath());
        log.info("Dispatcher Type   : {}", request.getDispatcherType());
        log.info("Email Header Set  : {}", email != null && !email.isBlank());
        log.info("User ID Header Set: {}", userId != null && !userId.isBlank());
        log.info("Authentication Exists: {}",
                SecurityContextHolder.getContext().getAuthentication() != null);

        try {

            if ((email == null && userId == null)
                    || SecurityContextHolder.getContext().getAuthentication() != null) {

                log.info("Decision: Skipping gateway authentication.");
                filterChain.doFilter(request, response);
                return;
            }

            if (email == null || email.isBlank()
                    || userId == null || userId.isBlank()) {

                log.warn("Decision: Incomplete gateway authentication headers.");
                response.setStatus(HttpStatus.UNAUTHORIZED.value());
                return;
            }

            log.info("Loading user from CustomUserDetailsService.");

            AppUser user =
                    (AppUser) userDetailsService.loadUserByUsername(email);

            log.info("User loaded successfully. User ID: {}", user.getId());

            if (!user.getId().toString().equals(userId)) {

                log.warn("Gateway user ID mismatch. Database ID: {}, Header ID: {}",
                        user.getId(), userId);

                response.setStatus(HttpStatus.UNAUTHORIZED.value());
                return;
            }

            UsernamePasswordAuthenticationToken authentication =
                    new UsernamePasswordAuthenticationToken(
                            user,
                            null,
                            user.getAuthorities()
                    );

            authentication.setDetails(
                    new WebAuthenticationDetailsSource().buildDetails(request)
            );

            SecurityContextHolder.getContext().setAuthentication(authentication);

            log.info("Gateway authentication successful.");

            filterChain.doFilter(request, response);

        } catch (org.springframework.security.core.userdetails.UsernameNotFoundException exception) {

            log.error("Gateway user not found.", exception);
            response.setStatus(HttpStatus.UNAUTHORIZED.value());

        } catch (Exception exception) {

            log.error("Unexpected error inside GatewayHeaderAuthenticationFilter.",
                    exception);
            throw exception;

        } finally {

            log.info("========== GATEWAY AUTH FILTER: AFTER ==========");
            log.info("Final Response Status: {}", response.getStatus());
            log.info("Response Location   : {}", response.getHeader("Location"));
            log.info("=================================================");
        }
    }
}
