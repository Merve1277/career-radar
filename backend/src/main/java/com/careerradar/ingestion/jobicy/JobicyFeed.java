package com.careerradar.ingestion.jobicy;

import com.careerradar.catalog.JobNormalizer;
import com.careerradar.catalog.JobicyCatalog;
import com.careerradar.ingestion.IngestionError;
import com.careerradar.ingestion.IngestionException;
import java.net.http.HttpClient;
import java.time.*;
import java.time.format.DateTimeFormatter;
import java.util.*;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

@Component
public class JobicyFeed {
    private final JobNormalizer normalizer;
    private volatile Instant turkeyValidatedUntil = Instant.MIN;

    public JobicyFeed(JobNormalizer normalizer) { this.normalizer = normalizer; }

    public record Result(List<JobicyCatalog.Record> rows, Map<Long,String> states, int fetched, String nextCursor) {
        public Result(List<JobicyCatalog.Record> rows, Map<Long,String> states, int fetched) {
            this(rows, states, fetched, null);
        }
    }

    public Result load(List<Long> queue, Runnable reserve, String cursor) {
        var factory = new JdkClientHttpRequestFactory(HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(10)).followRedirects(HttpClient.Redirect.NEVER).build());
        factory.setReadTimeout(Duration.ofSeconds(25));
        var client = RestClient.builder().requestFactory(factory).requestInterceptor((request, body, execution) -> {
            var response = execution.execute(request, body);
            int status = response.getStatusCode().value();
            if (status == 200) return response;
            try {
                if (status == 429) throw new IngestionException(IngestionError.RATE_LIMITED,
                        retryAfter(response.getHeaders().getFirst("Retry-After")));
                if (status == 401 || status == 403) throw new IngestionException(IngestionError.ACCESS_DENIED);
                throw new IngestionException(status >= 500 ? IngestionError.UPSTREAM_UNAVAILABLE : IngestionError.FETCH_FAILED);
            } finally { response.close(); }
        }).build();
        var adapter = new JobicyAdapter(client, normalizer);
        if (Instant.now().isBefore(turkeyValidatedUntil)) {
            adapter.reuseValidatedTurkey();
        } else {
            reserve.run();
            adapter.validateLocations();
            turkeyValidatedUntil = Instant.now().plus(Duration.ofHours(23));
        }
        reserve.run();
        var batch = adapter.fetch(false, 20, cursor);
        if (batch.invalid() != 0) throw new IngestionException(IngestionError.INVALID_RECORD);
        var unique = new LinkedHashMap<Long,JobicyAdapter.Entry>();
        for (var e : batch.entries()) unique.putIfAbsent(Long.valueOf(e.hit().job().externalId()), e);
        var ids = new LinkedHashSet<>(unique.keySet());
        for (Long id : queue) if (ids.size() < 100) ids.add(id);
        var states = new LinkedHashMap<Long,String>();
        if (!ids.isEmpty()) {
            reserve.run();
            var verified = adapter.statuses(ids);
            ids.forEach(id -> states.put(id, verified.getOrDefault(id, JobicyAdapter.Availability.UNKNOWN).name()));
        }
        return new Result(unique.entrySet().stream().map(pair -> {
            var e = pair.getValue();
            return new JobicyCatalog.Record(e.hit().job(), e.hit().applyUrl(), e.hit().location(), e.description(),
                    String.join(",", e.levels()), String.join(",", e.types()), e.eligibility().name(), states.get(pair.getKey()));
        }).toList(), states, batch.retrieved(), batch.nextCursor());
    }

    static Instant retryAfter(String header) {
        if (header == null) return null;
        try {
            if (header.matches("[0-9]+")) return Instant.now().plusSeconds(Long.parseLong(header));
            return ZonedDateTime.parse(header, DateTimeFormatter.RFC_1123_DATE_TIME).toInstant();
        } catch (DateTimeException | NumberFormatException | ArithmeticException invalid) { return null; }
    }
}
