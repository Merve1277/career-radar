package com.careerradar.catalog;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Catalog module service boundary for source registration and inspection. */
@Service
public class SourceRegistry {
    private final SourceRepository repository;

    SourceRegistry(SourceRepository repository) {
        this.repository = repository;
    }

    @Transactional(readOnly = true)
    public List<JobSource> findAll() {
        return repository.findAll();
    }

    @Transactional(readOnly = true)
    public Optional<JobSource> findByCode(String code) {
        return repository.findByCode(code);
    }

    Optional<JobSource> lockById(UUID id) {
        return repository.lockById(id);
    }

    void recordSuccess(UUID id, OffsetDateTime now) {
        repository.recordSuccess(id, now);
    }
}
