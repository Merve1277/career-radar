package com.careerradar.identity;

import java.time.Instant;
import java.util.UUID;
import java.util.Optional;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
class AccountStore {
    private final JdbcTemplate jdbc;

    AccountStore(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    UUID resolve(String issuer, String subject) {
        if (issuer == null || issuer.isBlank() || issuer.length() > 512
                || subject == null || subject.isBlank() || subject.length() > 255) {
            throw new IllegalArgumentException("Invalid OIDC identity");
        }
        return jdbc.queryForObject("""
                INSERT INTO accounts (id, issuer, subject) VALUES (?, ?, ?)
                ON CONFLICT (issuer, subject) DO UPDATE SET subject = EXCLUDED.subject
                RETURNING id
                """, UUID.class, UUID.randomUUID(), issuer, subject);
    }

    record Account(UUID id, Instant createdAt) {}

    Optional<Account> current(UUID id) {
        return jdbc.query("SELECT id, created_at FROM accounts WHERE id = ?",
                (r, i) -> new Account(r.getObject("id", UUID.class), r.getTimestamp("created_at").toInstant()), id).stream().findFirst();
    }
}
