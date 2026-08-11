package com.modernize.platform.config;

import com.modernize.platform.service.UserProvisioningService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;

@Component
@RequiredArgsConstructor
@Slf4j
public class UserProvisioningInterceptor implements HandlerInterceptor {

    private final UserProvisioningService userProvisioningService;

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth != null && auth.getPrincipal() instanceof Jwt jwt) {
            try {
                userProvisioningService.provisionFromJwt(jwt);
            } catch (Exception e) {
                // Best-effort sync only - never fail the actual request over this.
                log.warn("User provisioning failed for sub={}: {}", jwt.getSubject(), e.getMessage());
            }
        }
        return true;
    }
}
