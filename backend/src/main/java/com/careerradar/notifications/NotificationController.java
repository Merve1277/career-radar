package com.careerradar.notifications;

import java.time.Instant;
import java.util.List;
import java.util.UUID;
import com.careerradar.catalog.JobicyCatalog;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

@Controller
class NotificationController {
    private final JdbcTemplate jdbc;
    private final JobicyCatalog catalog;

    NotificationController(JdbcTemplate jdbc, JobicyCatalog catalog) {
        this.jdbc = jdbc;
        this.catalog = catalog;
    }

    record Preference(Boolean enabled, Boolean relevantOnly) {}
    record Notice(UUID id, UUID jobId, String title, String company, String availability,
                  Instant createdAt, boolean read, UUID applicationId, String eventDate,
                  String deadlineTime, Integer leadDays, boolean demo) {}
    record Inbox(boolean enabled, Instant baseline, long unread, List<Notice> items, boolean hasMore, boolean catalogEnabled, boolean relevantOnly) {}

    @GetMapping("/notifications")
    String page() { return "forward:/index.html"; }

    private void requireLocal() {
        if (!catalog.authorized()) throw new ResponseStatusException(HttpStatus.NOT_FOUND);
    }

    private static final String VISIBLE = """
            FROM (
                SELECT n.id,n.job_id,l.title,l.company,n.created_at,n.read_at,
                    CASE WHEN l.expires_at<=now() THEN 'EXPIRED' ELSE l.availability END AS state,
                    NULL::uuid AS application_id,NULL::date AS event_date,NULL::text AS deadline_time,
                    NULL::integer AS lead_days,false AS demo
                FROM opportunity_notifications n JOIN listings l ON l.job_id=n.job_id
                JOIN sources s ON s.id=l.source_id
                WHERE n.account_id=? AND ? AND NOT l.is_demo AND s.code='JOBICY' AND s.status='VERIFIED'
                    AND s.permission_ref='jobicy-local-review'
                UNION ALL
                SELECT r.id,NULL,a.position_title,a.company,r.due_at,r.read_at,r.kind,r.application_id,
                    r.event_date,CASE WHEN r.kind='DEADLINE' THEN to_char(a.deadline_time,'HH24:MI') END,
                    r.lead_days,a.demo
                FROM application_reminders r JOIN applications a ON (a.account_id,a.id)=(r.account_id,r.application_id)
                WHERE r.account_id=? AND r.due_at<=now()
            ) n
            """;

    @GetMapping("/api/v1/me/notifications/unread")
    @ResponseBody
    long unread(@AuthenticationPrincipal UUID account) {
        return count(account);
    }

    private long count(UUID account) {
        return jdbc.queryForObject("SELECT count(*) " + VISIBLE + " WHERE n.read_at IS NULL", Long.class, account, catalog.authorized(), account);
    }

    @GetMapping("/api/v1/me/notifications")
    @ResponseBody
    @Transactional(readOnly=true, isolation=Isolation.REPEATABLE_READ)
    Inbox inbox(@AuthenticationPrincipal UUID account, @RequestParam(defaultValue="0") int page) {
        boolean local = catalog.authorized();
        if (page < 0 || page > 1000000) throw new ResponseStatusException(HttpStatus.BAD_REQUEST);
        var baseline = jdbc.query("SELECT baseline FROM monitoring_preferences WHERE account_id=? AND enabled",
                (r,i) -> r.getTimestamp(1).toInstant(), account).stream().findFirst();
        long unread = count(account);
        var rows = jdbc.query("SELECT * " + VISIBLE + " ORDER BY n.created_at DESC,n.id LIMIT 21 OFFSET ?", (r,i) ->
                new Notice(r.getObject("id", UUID.class), r.getObject("job_id",UUID.class),r.getString("title"),
                        r.getString("company"),r.getString("state"),r.getTimestamp("created_at").toInstant(),
                        r.getTimestamp("read_at") != null, r.getObject("application_id",UUID.class),
                        r.getString("event_date"),r.getString("deadline_time"),r.getObject("lead_days",Integer.class),
                        r.getBoolean("demo")), account, local, account, page*20);
        boolean relevant = Boolean.TRUE.equals(jdbc.queryForObject(
                "SELECT EXISTS(SELECT 1 FROM monitoring_preferences WHERE account_id=? AND relevant_only)",
                Boolean.class, account));
        return new Inbox(baseline.isPresent(), baseline.orElse(null), unread, rows.stream().limit(20).toList(), rows.size()>20, local, relevant);
    }

    @PutMapping("/api/v1/me/notifications/preferences")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void preferences(@AuthenticationPrincipal UUID account, @RequestBody Preference preference) {
        requireLocal();
        if (preference.enabled()==null) throw new ResponseStatusException(HttpStatus.BAD_REQUEST);
        jdbc.update("""
            INSERT INTO monitoring_preferences(account_id,enabled,relevant_only) VALUES (?,?,coalesce(?,false))
            ON CONFLICT(account_id) DO UPDATE SET enabled=excluded.enabled,
                relevant_only=coalesce(?,monitoring_preferences.relevant_only),
                baseline=CASE WHEN monitoring_preferences.enabled IS DISTINCT FROM excluded.enabled
                    THEN clock_timestamp() ELSE monitoring_preferences.baseline END
            """, account, preference.enabled(), preference.relevantOnly(), preference.relevantOnly());
    }

    @PutMapping("/api/v1/me/notifications/{id}/read")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void markRead(@AuthenticationPrincipal UUID account,@PathVariable UUID id) {
        if (jdbc.update("""
            UPDATE application_reminders SET read_at=coalesce(read_at,clock_timestamp())
            WHERE account_id=? AND id=? AND due_at<=now()
            """,account,id)>0) return;
        requireLocal();
        if (jdbc.update("""
            UPDATE opportunity_notifications SET read_at=coalesce(read_at,clock_timestamp())
            WHERE account_id=? AND id=?
            """,account,id)==0) throw new ResponseStatusException(HttpStatus.NOT_FOUND);
    }
}
