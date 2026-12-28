package com.careerradar.notifications;

import com.careerradar.catalog.CatalogCandidates;
import com.careerradar.catalog.JobicyCatalog;
import com.careerradar.matching.MatchEngine;
import com.careerradar.profile.ProfileReader;
import java.sql.Timestamp;
import java.util.UUID;
import org.springframework.context.event.EventListener;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

@Component
class DiscoveryListener {
    private final JdbcTemplate jdbc;
    private final CatalogCandidates candidates;
    private final ProfileReader profiles;
    private final MatchEngine engine;

    DiscoveryListener(JdbcTemplate jdbc, CatalogCandidates candidates, ProfileReader profiles, MatchEngine engine) {
        this.jdbc=jdbc;
        this.candidates=candidates;
        this.profiles=profiles;
        this.engine=engine;
    }

    private record Subscriber(UUID account, boolean relevantOnly) {}

    @EventListener
    @Transactional(propagation=Propagation.MANDATORY)
    public void discovered(JobicyCatalog.Discovered event) {
        var job = candidates.visible(event.id()).stream().findFirst().orElse(null);
        if (job==null) return;
        var recipients = jdbc.query("""
            SELECT p.account_id,p.relevant_only FROM monitoring_preferences p
            WHERE p.enabled AND EXISTS (SELECT 1 FROM listings l WHERE l.job_id=?
                AND NOT l.is_demo AND l.active AND l.availability='ACTIVE'
                AND l.posted_at>p.baseline AND l.posted_at<=?)
            """,(r,i)->new Subscriber(r.getObject(1,UUID.class),r.getBoolean(2)),
                event.id(),Timestamp.from(event.checkedAt()));
        for (var subscriber : recipients) {
            if (subscriber.relevantOnly() && !engine.evaluate(profiles.read(subscriber.account()),job).relevant())
                continue;
            jdbc.update("""
                INSERT INTO opportunity_notifications(account_id,job_id) VALUES (?,?)
                ON CONFLICT(account_id,job_id) DO NOTHING
                """,subscriber.account(),event.id());
        }
    }
}
