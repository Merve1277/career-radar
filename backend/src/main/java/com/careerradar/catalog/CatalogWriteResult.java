package com.careerradar.catalog;

public record CatalogWriteResult(int accepted, int rejected, boolean complete, String errorCode) {
}
