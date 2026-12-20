package com.careerradar.ingestion;

import java.time.Duration;

@FunctionalInterface
interface RetrySleeper {
    void sleep(Duration delay) throws InterruptedException;
}
