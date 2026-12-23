package com.careerradar.tracking;

import java.time.Instant;
import java.time.LocalDate;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import com.careerradar.catalog.SavedOpportunity;
import com.careerradar.tracking.ApplicationInput.Status;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.http.HttpStatus;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/v1/me/applications")
class ApplicationController {
    private final JdbcTemplate jdbc;
    private final SavedOpportunity opportunities;

    ApplicationController(JdbcTemplate jdbc, SavedOpportunity opportunities) {
        this.jdbc = jdbc;
        this.opportunities = opportunities;
    }

    record Entry(UUID id, UUID jobId, boolean demo, String company, String position, String city,
                 String officialUrl, LocalDate deadline, LocalDate appliedOn, LocalDate interviewOn,
                 String notes, Status status, int version, Instant updatedAt, Recruitment recruitment) {}
    record Change(Status status, Instant changedAt) {}
    record Detail(Entry record, List<Change> history) {}
    record Board(List<Entry> items, Map<Status, Integer> counts, int demoCount) {}
    record Transition(Status status, Integer version) {}

    private static final RowMapper<Entry> ROW = (r, i) -> new Entry(
            r.getObject("id", UUID.class), r.getObject("job_id", UUID.class), r.getBoolean("demo"),
            r.getString("company"), r.getString("position_title"), r.getString("city"), r.getString("official_url"),
            r.getObject("deadline", LocalDate.class), r.getObject("applied_on", LocalDate.class),
            r.getObject("interview_on", LocalDate.class), r.getString("notes"), Status.valueOf(r.getString("status")),
            r.getInt("version"), r.getTimestamp("updated_at").toInstant(), Recruitment.from(r));

    @ExceptionHandler(HttpMessageNotReadableException.class)
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    void invalidPayload() {
        // Do not include personal input in conversion errors.
    }

    private static ResponseStatusException missing() {
        return new ResponseStatusException(HttpStatus.NOT_FOUND);
    }

    @GetMapping("/seed/{job}")
    SavedOpportunity.Seed seed(@AuthenticationPrincipal UUID account, @PathVariable UUID job) {
        return opportunities.find(account, job).orElseThrow(ApplicationController::missing);
    }

    @GetMapping
    Board list(@AuthenticationPrincipal UUID account) {
        var items = jdbc.query("SELECT * FROM applications WHERE account_id=? ORDER BY updated_at DESC, id", ROW, account);
        var counts = new EnumMap<Status, Integer>(Status.class);
        for (var status : Status.values()) counts.put(status, 0);
        int demo = 0;
        for (var item : items) {
            if (item.demo()) demo++;
            else counts.merge(item.status(), 1, Integer::sum);
        }
        return new Board(items, counts, demo);
    }

    private Entry owned(UUID account, UUID id) {
        return jdbc.query("SELECT * FROM applications WHERE account_id=? AND id=?", ROW, account, id)
                .stream().findFirst().orElseThrow(ApplicationController::missing);
    }

    @GetMapping("/{id}")
    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public Detail detail(@AuthenticationPrincipal UUID account, @PathVariable UUID id) {
        Entry item = owned(account, id);
        var history = jdbc.query("""
                SELECT h.status, h.changed_at FROM application_history h JOIN applications a ON a.id=h.application_id
                WHERE a.account_id=? AND a.id=? ORDER BY h.version DESC
                """, (r, i) -> new Change(Status.valueOf(r.getString(1)), r.getTimestamp(2).toInstant()), account, id);
        return new Detail(item, history);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @Transactional
    public Entry create(@AuthenticationPrincipal UUID account, @RequestBody ApplicationInput body) {
        boolean demo = body.jobId() == null ? Boolean.TRUE.equals(body.demo()) : seed(account, body.jobId()).demo();
        UUID id = UUID.randomUUID();
        try {
            jdbc.update("""
                    INSERT INTO applications(company,position_title,city,official_url,deadline,applied_on,interview_on,
                        notes,status,id,account_id,job_id,demo) VALUES (?,?,?,?,?,?,?,?,?,?,?,?,?)
                    """, append(body.values(), id, account, body.jobId(), demo));
        } catch (DuplicateKeyException duplicate) {
            throw new ResponseStatusException(HttpStatus.CONFLICT);
        }
        if (body.recruitment() != null)
            jdbc.update("UPDATE applications SET " + DETAILS + " WHERE account_id=? AND id=?",
                    append(details(body), account, id));
        return owned(account, id);
    }

    private static final String DETAILS = """
            category=?,application_url=?,quota=?,employment_type=?,recruitment_type=?,
            opens_on=?,deadline_time=?,exam_on=?,kpss_type=?,kpss_year=?,minimum_score=?,education=?,
            degrees=?,codes=?,requirements=?,documents=?,remind_week=?,remind_three=?,remind_one=?
            """;

    private static Object[] details(ApplicationInput body) {
        return body.recruitment().values(ApplicationInput.date(body.deadline()), ApplicationInput.date(body.appliedOn()));
    }

    private static Object[] append(Object[] fields, Object... suffix) {
        var args = java.util.Arrays.copyOf(fields, fields.length + suffix.length);
        System.arraycopy(suffix, 0, args, fields.length, suffix.length);
        return args;
    }

    private void check(UUID account, UUID id, int affected) {
        if (affected == 0) {
            owned(account, id);
            throw new ResponseStatusException(HttpStatus.CONFLICT);
        }
    }

    @PutMapping("/{id}")
    @Transactional
    public Entry edit(@AuthenticationPrincipal UUID account, @PathVariable UUID id, @RequestBody ApplicationInput body) {
        if (body.version() == null || body.version() < 0) throw ApplicationInput.invalid();
        try {
            Object[] fields = body.values();
            String extra = "";
            if (body.recruitment() != null) {
                fields = append(fields, details(body));
                extra = "," + DETAILS;
            } else if (ApplicationInput.date(body.deadline()) == null) {
                extra = ",deadline_time=NULL";
            }
            check(account, id, jdbc.update("""
                    UPDATE applications SET company=?,position_title=?,city=?,official_url=?,deadline=?,applied_on=?,
                        interview_on=?,notes=?,status=?%s,version=version+1,updated_at=clock_timestamp()
                    WHERE account_id=? AND id=? AND version=?
                    """.formatted(extra), append(fields, account, id, body.version())));
        } catch (DuplicateKeyException duplicate) {
            throw new ResponseStatusException(HttpStatus.CONFLICT);
        }
        return owned(account, id);
    }

    @PatchMapping("/{id}/status")
    @Transactional
    public Entry status(@AuthenticationPrincipal UUID account, @PathVariable UUID id, @RequestBody Transition body) {
        if (body.status() == null || body.version() == null || body.version() < 0) throw ApplicationInput.invalid();
        check(account, id, jdbc.update("""
                UPDATE applications SET status=?,version=version+1,updated_at=clock_timestamp()
                WHERE account_id=? AND id=? AND version=?
                """, body.status().name(), account, id, body.version()));
        return owned(account, id);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Transactional
    public void delete(@AuthenticationPrincipal UUID account, @PathVariable UUID id, @RequestParam int version) {
        if (version < 0) throw ApplicationInput.invalid();
        check(account, id, jdbc.update("DELETE FROM applications WHERE account_id=? AND id=? AND version=?",
                account, id, version));
    }
}
