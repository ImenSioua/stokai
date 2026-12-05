package com.stokai.web;

import com.stokai.config.JwtService;
import com.stokai.domain.AppUser;
import com.stokai.repo.AppUserRepository;
import com.stokai.service.BusinessException;
import com.stokai.web.Dtos.*;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private final AppUserRepository users;
    private final PasswordEncoder encoder;
    private final JwtService jwt;
    private final CurrentUser current;

    public AuthController(AppUserRepository users, PasswordEncoder encoder, JwtService jwt, CurrentUser current) {
        this.users = users;
        this.encoder = encoder;
        this.jwt = jwt;
        this.current = current;
    }

    @PostMapping("/login")
    public ResponseEntity<?> login(@RequestBody LoginRequest req) {
        AppUser u = req.email() == null ? null : users.findByEmail(req.email().trim().toLowerCase()).orElse(null);
        if (u == null || !u.isActive() || req.password() == null || !encoder.matches(req.password(), u.getPasswordHash())) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                    .body(Map.of("message", "E-mail ou mot de passe incorrect."));
        }
        return ResponseEntity.ok(new LoginResponse(jwt.issue(u), Mapper.user(u)));
    }

    @GetMapping("/me")
    public UserDto me(Authentication auth) {
        return Mapper.user(current.get(auth));
    }

    @PutMapping("/profile")
    public UserDto profile(@RequestBody ProfileForm form, Authentication auth) {
        AppUser u = current.get(auth);
        if (form.fullName() == null || form.fullName().isBlank()) {
            throw new BusinessException("Le nom est obligatoire.");
        }
        u.setFullName(form.fullName().trim());
        if (form.email() != null && !form.email().isBlank() && !form.email().equalsIgnoreCase(u.getEmail())) {
            if (users.existsByEmail(form.email().trim().toLowerCase())) {
                throw new BusinessException("Cette adresse e-mail est déjà utilisée.");
            }
            u.setEmail(form.email().trim().toLowerCase());
        }
        return Mapper.user(users.save(u));
    }

    @PutMapping("/password")
    public Map<String, String> password(@RequestBody PasswordForm form, Authentication auth) {
        AppUser u = current.get(auth);
        if (form.current() == null || !encoder.matches(form.current(), u.getPasswordHash())) {
            throw new BusinessException("Le mot de passe actuel est incorrect.");
        }
        if (form.next() == null || form.next().length() < 8) {
            throw new BusinessException("Le nouveau mot de passe doit contenir au moins 8 caractères.");
        }
        u.setPasswordHash(encoder.encode(form.next()));
        users.save(u);
        return Map.of("message", "Mot de passe modifié.");
    }
}
