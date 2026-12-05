package com.stokai.config;

import com.nimbusds.jose.jwk.source.ImmutableSecret;
import com.stokai.domain.AppUser;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;
import org.springframework.stereotype.Service;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;

/** Crée les jetons JWT (signés HS256) remis au frontend après la connexion. */
@Service
public class JwtService {

    private final JwtEncoder encoder;
    private final long ttlHours;

    public JwtService(@Value("${stokai.jwt.secret}") String secret,
                      @Value("${stokai.jwt.ttl-hours:12}") long ttlHours) {
        byte[] key = secret.getBytes(StandardCharsets.UTF_8);
        this.encoder = new NimbusJwtEncoder(new ImmutableSecret<>(key));
        this.ttlHours = ttlHours;
    }

    public String issue(AppUser user) {
        Instant now = Instant.now();
        JwsHeader header = JwsHeader.with(MacAlgorithm.HS256).build();
        JwtClaimsSet claims = JwtClaimsSet.builder()
                .subject(user.getEmail())
                .issuedAt(now)
                .expiresAt(now.plus(ttlHours, ChronoUnit.HOURS))
                .claim("roles", List.of(user.getRole().name()))
                .claim("uid", user.getId())
                .build();
        return encoder.encode(JwtEncoderParameters.from(header, claims)).getTokenValue();
    }
}
