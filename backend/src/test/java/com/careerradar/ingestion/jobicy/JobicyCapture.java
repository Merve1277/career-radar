package com.careerradar.ingestion.jobicy;

import com.careerradar.catalog.JobNormalizer;
import java.net.http.HttpClient;
import java.nio.file.*;
import java.time.*;
import java.util.*;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.web.client.RestClient;
import tools.jackson.databind.json.JsonMapper;

/** Explicit local integration probe, never run by Surefire or Spring. */
public final class JobicyCapture {
    public static void main(String[] args) throws Exception {
        if (args.length != 2 || !args[0].equals("--local-jobicy")) throw new IllegalArgumentException();
        Path dir = Path.of(args[1]);
        Files.createFile(dir.resolve("started"));
        System.setProperty("jdk.httpclient.disableRetryConnect", "true");
        var transport = new JdkClientHttpRequestFactory(HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(10)).followRedirects(HttpClient.Redirect.NEVER).build());
        transport.setReadTimeout(Duration.ofSeconds(25));
        var client = RestClient.builder().requestFactory(transport).requestInterceptor((request, body, next) -> {
            System.out.println(Instant.now() + " " + request.getURI().getPath());
            var response = next.execute(request, body);
            System.out.println(response.getStatusCode());
            if (response.getStatusCode().is3xxRedirection()) {
                response.close();
                throw new IllegalStateException("REDIRECT");
            }
            return response;
        }).build();
        var adapter = new JobicyAdapter(client, new JobNormalizer());
        adapter.validateLocations();
        Thread.sleep(61000);
        var batch = adapter.fetch(false, 20);
        System.out.printf("retrieved=%d invalid=%d%n", batch.retrieved(), batch.invalid());
        if (batch.entries().isEmpty() || batch.invalid() > 0) throw new IllegalStateException("INVALID_BATCH");
        var ids = batch.entries().stream().map(e -> Long.valueOf(e.hit().job().externalId())).distinct().toList();
        Thread.sleep(61000);
        var states = adapter.statuses(ids);
        var verified = Instant.now();
        var entries = batch.entries().stream().map(e -> e.withStatus(states.getOrDefault(
                Long.valueOf(e.hit().job().externalId()), JobicyAdapter.Availability.UNKNOWN))).toList();
        JsonMapper.builder().build().writeValue(dir.resolve("capture.json").toFile(),
                Map.of("checkedAt", verified, "entries", entries));
        System.out.printf("unique=%d checked=%s%n", ids.size(), verified);
    }
}
