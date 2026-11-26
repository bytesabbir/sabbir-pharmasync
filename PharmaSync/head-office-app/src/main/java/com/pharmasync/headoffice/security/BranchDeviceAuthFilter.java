package com.pharmasync.headoffice.security;

import com.pharmasync.headoffice.repository.BranchRepository;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.List;

/**
 * Authenticates branch synchronization devices using X-Branch-Id and X-Device-Secret headers.
 */
@Component
public class BranchDeviceAuthFilter extends OncePerRequestFilter {

    private final BranchRepository branchRepository;

    public BranchDeviceAuthFilter(BranchRepository branchRepository) {
        this.branchRepository = branchRepository;
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        return !request.getRequestURI().startsWith("/api/sync/");
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain filterChain)
            throws ServletException, IOException {

        String branchId = request.getHeader("X-Branch-Id");
        String secret = request.getHeader("X-Device-Secret");

        if (branchId == null || secret == null) {
            response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
            response.getWriter().write("Missing X-Branch-Id or X-Device-Secret header");
            return;
        }

        boolean valid = branchRepository.findById(branchId)
                .map(b -> b.getDeviceSecret().equals(secret))
                .orElse(false);

        if (!valid) {
            response.setStatus(HttpServletResponse.SC_FORBIDDEN);
            response.getWriter().write("Invalid branch device credentials");
            return;
        }

        UsernamePasswordAuthenticationToken auth = new UsernamePasswordAuthenticationToken(
                branchId, null, List.of(new SimpleGrantedAuthority("ROLE_BRANCH_DEVICE")));
        SecurityContextHolder.getContext().setAuthentication(auth);
        filterChain.doFilter(request, response);
    }
}
