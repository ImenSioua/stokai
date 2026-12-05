package com.stokai.web;

import com.stokai.domain.AppUser;
import com.stokai.domain.Role;
import com.stokai.repo.AppUserRepository;
import com.stokai.repo.SiteRepository;
import com.stokai.service.BusinessException;
import com.stokai.service.NotFoundException;
import com.stokai.web.Dtos.UserDto;
import com.stokai.web.Dtos.UserForm;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/** Gestion des utilisateurs : réservée à l'administrateur (voir SecurityConfig). */
@RestController
@RequestMapping("/api/users")
public class UserController {

    private final AppUserRepository users;
    private final SiteRepository sites;
    private final PasswordEncoder encoder;

    public UserController(AppUserRepository users, SiteRepository sites, PasswordEncoder encoder) {
        this.users = users;
        this.sites = sites;
        this.encoder = encoder;
    }

    @GetMapping
    public List<UserDto> list() {
        return users.findAll().stream().map(Mapper::user).toList();
    }

    @PostMapping
    public UserDto create(@RequestBody UserForm f) {
        if (f.fullName() == null || f.fullName().isBlank() || f.email() == null || f.email().isBlank()) {
            throw new BusinessException("Le nom et l'adresse e-mail sont obligatoires.");
        }
        if (f.password() == null || f.password().length() < 8) {
            throw new BusinessException("Le mot de passe doit contenir au moins 8 caractères.");
        }
        if (users.existsByEmail(f.email().trim().toLowerCase())) {
            throw new BusinessException("Cette adresse e-mail est déjà utilisée.");
        }
        AppUser u = new AppUser();
        fill(u, f);
        u.setPasswordHash(encoder.encode(f.password()));
        return Mapper.user(users.save(u));
    }

    @PutMapping("/{id}")
    public UserDto update(@PathVariable Long id, @RequestBody UserForm f) {
        AppUser u = users.findById(id).orElseThrow(() -> new NotFoundException("Utilisateur introuvable."));
        fill(u, f);
        if (f.password() != null && !f.password().isBlank()) {
            if (f.password().length() < 8) {
                throw new BusinessException("Le mot de passe doit contenir au moins 8 caractères.");
            }
            u.setPasswordHash(encoder.encode(f.password()));
        }
        return Mapper.user(users.save(u));
    }

    private void fill(AppUser u, UserForm f) {
        if (f.fullName() != null && !f.fullName().isBlank()) {
            u.setFullName(f.fullName().trim());
        }
        if (f.email() != null && !f.email().isBlank()) {
            u.setEmail(f.email().trim().toLowerCase());
        }
        try {
            u.setRole(f.role() == null ? (u.getRole() == null ? Role.MAGASINIER : u.getRole()) : Role.valueOf(f.role()));
        } catch (IllegalArgumentException e) {
            throw new BusinessException("Rôle inconnu : choisissez ADMIN ou MAGASINIER.");
        }
        u.setSite(f.siteId() == null ? null : sites.findById(f.siteId())
                .orElseThrow(() -> new NotFoundException("Site introuvable.")));
        if (f.active() != null) {
            u.setActive(f.active());
        }
    }
}
