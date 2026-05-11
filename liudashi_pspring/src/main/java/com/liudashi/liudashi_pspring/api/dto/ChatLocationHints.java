package com.liudashi.liudashi_pspring.api.dto;

public record ChatLocationHints(Double latitude, Double longitude, String weatherCity) {

    public static final ChatLocationHints EMPTY = new ChatLocationHints(null, null, null);

    public boolean hasValidCoordinates() {
        return latitude != null && longitude != null
                && !latitude.isNaN() && !longitude.isNaN()
                && latitude >= -90 && latitude <= 90
                && longitude >= -180 && longitude <= 180;
    }

    public String explicitCity() {
        return weatherCity != null ? weatherCity.strip() : "";
    }
}
