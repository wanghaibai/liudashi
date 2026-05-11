package com.liudashi.liudashi_agent.api.dto;

/**
 * 可选客户端提示：用于天气等基于位置的能力（见 {@code liudashi.weather}）。
 */
public record ChatLocationHints(Double latitude, Double longitude, String weatherCity) {

    public static final ChatLocationHints EMPTY = new ChatLocationHints(null, null, null);

    public boolean hasValidCoordinates() {
        if (latitude == null || longitude == null) {
            return false;
        }
        return latitude >= -90.0 && latitude <= 90.0 && longitude >= -180.0 && longitude <= 180.0;
    }

    public String explicitCity() {
        return weatherCity != null ? weatherCity.strip() : "";
    }
}
