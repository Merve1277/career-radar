package com.careerradar.catalog;

import java.sql.Timestamp;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.LinkedHashMap;
import java.util.UUID;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class JobicyCatalog {
    public record Record(NormalizedJob job, String url, String region, String description, String levels,
                         String types, String eligibility, String availability) {}

    public record Discovered(UUID id, Instant checkedAt) {}
    private final org.springframework.context.ApplicationEventPublisher events;
    private final LocalCatalog local;
    private final JdbcTemplate jdbc;
    private final SourceRegistry registry;

    JobicyCatalog(LocalCatalog local, JdbcTemplate jdbc, SourceRegistry registry, org.springframework.context.ApplicationEventPublisher events) {
        this.events = events;
        this.local = local;
        this.jdbc = jdbc;
        this.registry = registry;
    }

    @Transactional
    public void ingest(List<Record> records, Instant checkedAt) {
        if (!local.enabled || records.size() > 20 || checkedAt.isAfter(Instant.now()))
            throw new IllegalArgumentException("INVALID_LOCAL_IMPORT");
        UUID id = registry.findByCode("JOBICY").orElseThrow().id();
        JobSource source = registry.lockById(id).filter(local::permits).orElseThrow();
        if (source.lastSuccessAt() != null && checkedAt.isBefore(source.lastSuccessAt()))
            throw new IllegalArgumentException("STALE_IMPORT");
        Timestamp checked = Timestamp.from(checkedAt);
        for (var row : records) {
            var job = row.job();
            if (!job.externalId().matches("[1-9][0-9]{0,18}") || job.workMode() != WorkMode.REMOTE
                    || job.cityCode() != null || !row.url().matches("https://jobicy[.]com/jobs/"
                    + job.externalId() + "-[a-zA-Z0-9_-]+")) throw new IllegalArgumentException("INVALID_JOBICY_JOB");
            var existing = jdbc.queryForList("SELECT job_id FROM listings WHERE source_id=? AND external_id=?",
                    UUID.class, id, job.externalId());
            UUID jobId = existing.isEmpty() ? UUID.randomUUID() : existing.get(0);
            Timestamp posted = Timestamp.from(job.postedAt());
            jdbc.update("""
                INSERT INTO jobs(id,is_demo,first_published_at,closed_at,created_at,updated_at)
                VALUES (?,false,?,?,now(),now()) ON CONFLICT(id) DO UPDATE SET
                closed_at=excluded.closed_at, updated_at=now()
                """, jobId, posted, "CLOSED".equals(row.availability()) ? checked : null);
            jdbc.update("""
                INSERT INTO listings(id,source_id,external_id,job_id,is_demo,last_seen_at,active,title,company,
                    normalized_title,normalized_company,level,work_mode,employment_type,apply_url,posted_at,
                    expires_at,description,region,eligibility,availability,verified_at,source_levels,source_types,created_at,updated_at)
                VALUES (?,?,?,?,false,?,?,?,?,?,?,?,'REMOTE',?,?,?,?,?,?,?,?,?,?,?,now(),now())
                ON CONFLICT(source_id,external_id) DO UPDATE SET
                    last_seen_at=excluded.last_seen_at,active=excluded.active,title=excluded.title,company=excluded.company,
                    normalized_title=excluded.normalized_title,normalized_company=excluded.normalized_company,
                    level=excluded.level,employment_type=excluded.employment_type,apply_url=excluded.apply_url,
                    posted_at=excluded.posted_at,expires_at=excluded.expires_at,description=excluded.description,
                    region=excluded.region,eligibility=excluded.eligibility,availability=excluded.availability,
                    verified_at=excluded.verified_at,source_levels=excluded.source_levels,source_types=excluded.source_types,
                    updated_at=now()
                """, UUID.randomUUID(), id, job.externalId(), jobId, checked, "ACTIVE".equals(row.availability()),
                    job.title(), job.company(), job.normalizedTitle(), job.normalizedCompany(),
                    job.level() == null ? null : job.level().name(),
                    job.employmentType() == null ? null : job.employmentType().name(), row.url(), posted,
                    job.expiresAt() == null ? null : Timestamp.from(job.expiresAt()), row.description(), row.region(),
                    row.eligibility(), row.availability(), checked, row.levels(), row.types());
        }
        registry.recordSuccess(id, checkedAt.atOffset(java.time.ZoneOffset.UTC));
    }

    public boolean localEnabled() { return local.enabled; }

    public boolean authorized() {
        return local.enabled && registry.findByCode("JOBICY").filter(JobSource::localJobicyAllowed).isPresent();
    }

    public List<Long> verificationQueue() {
        return jdbc.queryForList("""
            SELECT external_id::bigint FROM listings WHERE source_id=(SELECT id FROM sources WHERE code='JOBICY')
            AND NOT is_demo AND availability IS DISTINCT FROM 'CLOSED'
            ORDER BY verified_at NULLS FIRST, external_id LIMIT 100
            """, Long.class);
    }

    public record Changes(int discovered, int updated, int active, int closed, int unknown) {}

    private Map<String, Object> snapshot(Map<Long,String> checked) {
        Map<String, Object> data = new LinkedHashMap<>();
        if (checked.isEmpty()) return data;
        new org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate(jdbc).query("""
            SELECT external_id, jsonb_build_array(title,company,description,apply_url,posted_at,expires_at,
                region,eligibility,source_levels,source_types,availability)::text AS content
            FROM listings WHERE source_id=(SELECT id FROM sources WHERE code='JOBICY') AND external_id IN (:ids)
            """, Map.of("ids",checked.keySet().stream().map(String::valueOf).toList()), (org.springframework.jdbc.core.RowCallbackHandler)
                r -> data.put(r.getString(1), r.getString(2)));
        return data;
    }

    @Transactional
    public Changes synchronize(List<Record> records, Map<Long,String> checked, Instant time) {
        var source = registry.findByCode("JOBICY").orElseThrow();
        registry.lockById(source.id()).filter(local::permits).orElseThrow();
        var before = snapshot(checked);
        ingest(records, time);
        var seen = records.stream().map(r -> r.job().externalId()).collect(java.util.stream.Collectors.toSet());
        var stamp = Timestamp.from(time);
        for (var item : checked.entrySet()) {
            if (seen.contains(item.getKey().toString())) continue;
            jdbc.update("""
                WITH changed AS (
                  UPDATE listings SET availability=?, active=?, verified_at=?, updated_at=now()
                  WHERE source_id=? AND external_id=? AND NOT is_demo RETURNING job_id
                ) UPDATE jobs SET closed_at=CASE WHEN ? THEN coalesce(closed_at,?) ELSE NULL END,updated_at=now()
                    WHERE id IN (SELECT job_id FROM changed)
                """, item.getValue(), "ACTIVE".equals(item.getValue()), stamp, source.id(), item.getKey().toString(),
                    "CLOSED".equals(item.getValue()), stamp);
        }
        var after = snapshot(checked);
        int updated = 0;
        for (var item : after.entrySet()) {
            if (!before.containsKey(item.getKey())) {
                jdbc.queryForList("""
                    SELECT job_id FROM listings WHERE source_id=? AND external_id=? AND NOT is_demo
                    AND active AND availability='ACTIVE' AND posted_at<=?
                    AND (expires_at IS NULL OR expires_at>clock_timestamp())
                    """, UUID.class, source.id(), item.getKey(), stamp)
                    .forEach(id -> events.publishEvent(new Discovered(id, time)));
            } else if (!item.getValue().equals(before.get(item.getKey()))) updated++;
        }
        return new Changes(after.size()-before.size(), updated,
                java.util.Collections.frequency(checked.values(),"ACTIVE"),
                java.util.Collections.frequency(checked.values(),"CLOSED"),
                java.util.Collections.frequency(checked.values(),"UNKNOWN"));
    }
}
