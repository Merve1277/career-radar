package com.careerradar.ingestion.jobicy;

import com.careerradar.catalog.JobNormalizer;
import java.nio.file.*;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

/** Offline replay of the approved capture. No network fallback or application context. */
public final class JobicyReplay {
    public static void main(String[] args) throws Exception {
        var dir = Path.of(args[0]);
        var builder = RestClient.builder();
        var server = MockRestServiceServer.bindTo(builder).build();
        for (String name : new String[]{"locations", "tr", "junior", "status"}) {
            var url = Files.readString(dir.resolve(name + ".url")).strip();
            server.expect(requestTo(url)).andRespond(withSuccess(
                    Files.readAllBytes(dir.resolve(name + ".json")), MediaType.APPLICATION_JSON));
        }
        var ticks = new java.util.concurrent.atomic.AtomicLong();
        var adapter = new JobicyAdapter(builder.build(), new JobNormalizer(),
                new PilotBudget(() -> ticks.addAndGet(61_000_000_000L)));
        var store = new JobicyPilotStore(dir);
        adapter.validateLocations();
        for (boolean junior : new boolean[]{false, true}) {
            var batch = adapter.fetch(junior, 10);
            System.out.printf("retrieved=%d invalid=%d duplicates=%d%n",
                    batch.retrieved(), batch.invalid(), store.ingest(batch));
        }
        store.refresh(adapter);
        server.verify();
        System.out.printf("unique=%d accepted=%d%n", store.entries().size(), store.accepted().size());
    }
}
