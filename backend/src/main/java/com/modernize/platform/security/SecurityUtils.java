package com.modernize.platform.security;

import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.stereotype.Component;

import java.util.Collections;
import java.util.List;
import java.util.stream.Collectors;

@Component
public class SecurityUtils {

    public String getCurrentUserId() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth != null && auth.getPrincipal() instanceof Jwt jwt) {
            return jwt.getSubject();
        }
        return null;
    }

    public String getCurrentUserEmail() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth != null && auth.getPrincipal() instanceof Jwt jwt) {
            return jwt.getClaimAsString("email");
        }
        return null;
    }

    // P1 fix: organizationId is derived from the email domain rather than a
    // real org-management feature, which doesn't exist anywhere in the
    // product yet (no Cognito custom attribute, no admin UI) - see
    // UserProvisioningService for the persisted User.organizationId this
    // mirrors. Used to scope Project.visibility == "TEAM" (RBACService /
    // ProjectAccessService); PRIVATE/PUBLIC visibility is unaffected.
    public String getCurrentUserOrganizationId() {
        return deriveOrganizationId(getCurrentUserEmail());
    }

    public static String deriveOrganizationId(String email) {
        if (email == null) return null;
        int at = email.indexOf('@');
        return at > 0 && at < email.length() - 1 ? email.substring(at + 1).toLowerCase() : null;
    }

    public List<String> getCurrentUserRoles() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth != null) {
            return auth.getAuthorities().stream()
                .map(GrantedAuthority::getAuthority)
                .collect(Collectors.toList());
        }
        return Collections.emptyList();
    }

    public boolean isAdmin() {
        return getCurrentUserRoles().contains("ROLE_ADMIN");
    }

    public boolean isAnalyst() {
        return getCurrentUserRoles().contains("ROLE_ANALYST");
    }

    public boolean isViewer() {
        return getCurrentUserRoles().contains("ROLE_VIEWER");
    }

    public boolean isOwner(String ownerId) {
        String currentUserId = getCurrentUserId();
        return currentUserId != null && currentUserId.equals(ownerId);
    }

    public boolean canAccessProject(String projectOwnerId) {
        return isAdmin() || isOwner(projectOwnerId);
    }
}