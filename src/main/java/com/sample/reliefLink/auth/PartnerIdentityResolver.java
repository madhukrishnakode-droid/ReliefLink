package com.sample.reliefLink.auth;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;

import java.security.Principal;

@Component
public class PartnerIdentityResolver {

    private final AppUserRepository appUserRepository;

    public PartnerIdentityResolver(AppUserRepository appUserRepository) {
        this.appUserRepository = appUserRepository;
    }

    public Long requirePartnerId(Principal principal) {
        if (principal == null) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Authentication required");
        }

        AppUser user = appUserRepository.findByEmailIgnoreCase(principal.getName())
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.UNAUTHORIZED,
                        "Authenticated account not found"));

        if (user.getRole() != Role.PARTNER || user.getPartnerId() == null) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "Partner account required");
        }
        return user.getPartnerId();
    }

    public AppUser requireUser(Principal principal) {
        if (principal == null) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Authentication required");
        }
        return appUserRepository.findByEmailIgnoreCase(principal.getName())
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.UNAUTHORIZED,
                        "Authenticated account not found"));
    }
}
