package com.careerradar.ingestion.jobicy;

import java.io.IOException;
import java.nio.file.*;
import java.util.*;
import tools.jackson.databind.json.JsonMapper;
import static com.careerradar.ingestion.jobicy.JobicyAdapter.*;

/** Single-writer, local pilot only. No catalog or datasource access. */
final class JobicyPilotStore {
    private final Map<Long, Entry> records = new LinkedHashMap<>();
    private final Path file;
    private final JsonMapper mapper = JsonMapper.builder().build();

    JobicyPilotStore(Path directory) {
        file = directory.resolve("jobicy-pilot.json");
        if (Files.exists(file)) {
            for (Entry entry : mapper.readValue(file.toFile(), Entry[].class)) {
                if (!"JOBICY".equals(entry.hit().sourceCode())) throw new IllegalArgumentException("WRONG_SOURCE");
                records.put(Long.valueOf(entry.hit().job().externalId()), entry);
            }
        }
    }

    int ingest(Batch batch) throws IOException {
        int duplicates = 0;
        for (Entry entry : batch.entries()) {
            long id = Long.parseLong(entry.hit().job().externalId());
            Entry previous = records.get(id);
            if (previous != null) duplicates++;
            records.put(id, previous == null ? entry : entry.withStatus(previous.availability()));
        }
        save();
        return duplicates;
    }

    void refresh(JobicyAdapter adapter) throws IOException {
        if (records.isEmpty()) return;
        var status = adapter.statuses(records.keySet());
        records.replaceAll((id, entry) -> entry.withStatus(status.getOrDefault(id, Availability.UNKNOWN)));
        save();
    }

    List<Entry> entries() { return List.copyOf(records.values()); }

    List<Entry> accepted() {
        return entries().stream().filter(e -> e.availability() == Availability.ACTIVE
                && e.eligibility() != Eligibility.UNCONFIRMED).toList();
    }

    private void save() throws IOException {
        Path tmp = Files.createTempFile(file.getParent(), "jobicy-", ".tmp");
        try {
            mapper.writeValue(tmp.toFile(), records.values());
            Files.move(tmp, file, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
        } finally {
            Files.deleteIfExists(tmp);
        }
    }
}
