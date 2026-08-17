package com.modernize.platform.service;

import com.modernize.platform.model.User;
import com.modernize.platform.repository.UserRepository;
import com.modernize.platform.security.SecurityUtils;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;

// Keeps the local `users` table in sync with Cognito. That table existed with no
// writer anywhere in the app - every login/signup only ever touched Cognito, so it
// was permanently empty. This mirrors each authenticated JWT into a local row on
// every request rather than adding new signup-specific plumbing, so it covers both
// freshly self-registered users and anyone who already had a Cognito account.
@Service
@RequiredArgsConstructor
@Slf4j
public class UserProvisioningService {

    private final UserRepository userRepository;
    private final SecurityUtils securityUtils;

    public void provisionFromJwt(Jwt jwt) {
        String cognitoSub = jwt.getSubject();
        String email = jwt.getClaimAsString("email");
        if (cognitoSub == null || email == null) {
            return;
        }

        User user = userRepository.findByCognitoSub(cognitoSub)
            .or(() -> userRepository.findByEmail(email))
            .orElseGet(() -> User.builder().cognitoSub(cognitoSub).build());

        user.setCognitoSub(cognitoSub);
        user.setEmail(email);
        String name = jwt.getClaimAsString("name");
        if (name != null) {
            user.setFullName(name);
        }
        user.setOrganizationId(SecurityUtils.deriveOrganizationId(email));
        user.setRole(resolveRole());
        user.setLastLoginAt(LocalDateTime.now());

        boolean isNew = user.getId() == null;
        userRepository.save(user);
        if (isNew) {
            log.info("Provisioned new local user row for cognitoSub={} email={}", cognitoSub, email);
        }
    }

    // Cognito groups are the authoritative source of role/authorization elsewhere
    // in the app (SecurityUtils, @PreAuthorize checks), so the local row is kept
    // in lockstep with them rather than allowed to drift independently.
    private User.UserRole resolveRole() {
        if (securityUtils.isAdmin()) {
            return User.UserRole.ADMIN;
        }
        if (securityUtils.isViewer()) {
            return User.UserRole.VIEWER;
        }
        return User.UserRole.USER;
    }
}
