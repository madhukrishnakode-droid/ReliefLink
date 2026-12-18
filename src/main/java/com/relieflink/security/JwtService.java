package com.relieflink.security;

import java.util.Date;

import javax.crypto.SecretKey;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.stereotype.Service;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.io.Decoders;
import io.jsonwebtoken.security.Keys;

@Service
public class JwtService {

    @Value("${jwt.secret}")
    private String secret;

    @Value("${jwt.expiration}")
    private long expiration;

    private SecretKey getSigningKey() {

        byte[] keyBytes =
            Decoders.BASE64.decode(secret);

        return Keys.hmacShaKeyFor(keyBytes);
    }

    public String generateToken(UserDetails user) {

        return Jwts.builder()
            .subject(user.getUsername())
            .issuedAt(new Date())
            .expiration(
                new Date(
                    System.currentTimeMillis()
                    + expiration
                )
            )
            .signWith(getSigningKey())
            .compact();
    }

    private Claims extractClaims(String token) {

        return Jwts.parser()
            .verifyWith(getSigningKey())
            .build()
            .parseSignedClaims(token)
            .getPayload();
    }

    public String extractUsername(String token) {

        return extractClaims(token).getSubject();
    }

    public boolean isTokenValid(
            String token,
            UserDetails user) {

        Claims claims = extractClaims(token);

        return claims.getSubject()
                     .equals(user.getUsername())
            && claims.getExpiration()
                     .after(new Date());
    }
}