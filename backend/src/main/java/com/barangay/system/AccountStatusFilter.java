package com.barangay.system;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;

import java.io.IOException;

import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

@Component
public class AccountStatusFilter extends OncePerRequestFilter {

    private final StaffService staffService;

    public AccountStatusFilter(StaffService staffService) {
        this.staffService = staffService;
    }

    @Override
    protected boolean shouldNotFilter(
        HttpServletRequest request
    ) {

        String path = request.getServletPath();

        return !path.startsWith("/api/") ||
            path.equals("/api/auth/login");
    }

    @Override
    protected void doFilterInternal(
        HttpServletRequest request,
        HttpServletResponse response,
        FilterChain filterChain
    ) throws ServletException, IOException {

        HttpSession session = request.getSession(false);

        if (session != null &&
            session.getAttribute("profile")
                instanceof AuthService.Profile profile) {

            String role =
                staffService.currentRole(profile.userID());

            boolean active =
                "user".equals(role) ||
                "staff".equals(role) ||
                "admin".equals(role);

            if (!active) {

                session.invalidate();

                response.setStatus(401);
                response.setContentType("application/json");
                response.setCharacterEncoding("UTF-8");

                response.getWriter().write(
                    "{\"error\":\"login.errors.unauthorized\"}"
                );

                return;
            }
        }

        filterChain.doFilter(request, response);
    }
}