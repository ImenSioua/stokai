package com.stokai.web;

import com.stokai.domain.AppUser;
import com.stokai.repo.AppUserRepository;
import com.stokai.service.NotFoundException;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Component;

/** Retrouve l'utilisateur connecté à partir du jeton JWT (le « sujet » du jeton est son e-mail). */
@Component
public class CurrentUser {

    private final AppUserRepository users;

    public CurrentUser(AppUserRepository users) {
        this.users = users;
    }

    public AppUser get(Authentication auth) {
        return users.findByEmail(auth.getName()).orElseThrow(() -> new NotFoundException("Utilisateur introuvable."));
    }
}
