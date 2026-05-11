package com.liudashi.liudashi_agent.weather;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.liudashi.liudashi_agent.api.dto.ChatLocationHints;
import com.liudashi.liudashi_agent.config.WeatherProperties;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;
import org.springframework.web.util.UriComponentsBuilder;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 使用 Open-Meteo 免费接口拉取当前天气摘要（无 API Key，适合联调）。
 * 详见仓库 {@code docs/VECTOR_RAG_AND_WEATHER_TOOLS.md}。
 */
@Service
public class OpenMeteoWeatherService {

    private static final Logger log = LoggerFactory.getLogger(OpenMeteoWeatherService.class);

    /** 如「北京天气」「今天上海天气怎么样」 */
    private static final Pattern CITY_BEFORE_WEATHER = Pattern.compile(
            "(?:今天|现在)?\\s*([\\u4e00-\\u9fa5]{2,10})[市县区州]?\\s*的?\\s*天气");

    private final WeatherProperties weatherProperties;
    /** 不依赖 Spring 是否注册 ObjectMapper（webmvc-only 场景） */
    private final ObjectMapper objectMapper = new ObjectMapper();
    private final RestClient http = RestClient.builder().build();

    public OpenMeteoWeatherService(WeatherProperties weatherProperties) {
        this.weatherProperties = weatherProperties;
    }

    /**
     * @return 注入模型的简短中文摘录；无天气意图或未解析到位置时为空
     */
    public Optional<String> buildSnippetForModel(String userMessage, ChatLocationHints hints) {
        if (!weatherProperties.effectiveEnabled()) {
            return Optional.empty();
        }
        String msg = userMessage == null ? "" : userMessage;
        if (!msg.contains("天气")) {
            return Optional.empty();
        }

        try {
            Optional<GeoPoint> point = resolvePoint(msg, hints);
            if (point.isEmpty()) {
                return Optional.of(
                        "用户询问了天气，但未提供可解析的城市名，也未附带有效经纬度。"
                                + "请用一两句话请用户说明城市（例如「北京天气」），或在前端授权地理位置后重试。");
            }
            GeoPoint p = point.get();
            String forecastUri = UriComponentsBuilder.fromUriString("https://api.open-meteo.com/v1/forecast")
                    .queryParam("latitude", p.lat())
                    .queryParam("longitude", p.lon())
                    .queryParam("current", "temperature_2m,relative_humidity_2m,weather_code,wind_speed_10m")
                    .queryParam("timezone", "Asia/Shanghai")
                    .toUriString();
            String body = http.get().uri(forecastUri).retrieve().body(String.class);
            JsonNode root = objectMapper.readTree(body);
            JsonNode cur = root.path("current");
            if (cur.isMissingNode()) {
                return Optional.of("天气接口未返回当前数据，请简要说明暂时无法提供实况。");
            }
            double temp = cur.path("temperature_2m").asDouble(Double.NaN);
            int code = cur.path("weather_code").asInt(-1);
            double rh = cur.path("relative_humidity_2m").asDouble(Double.NaN);
            double wind = cur.path("wind_speed_10m").asDouble(Double.NaN);
            String time = cur.path("time").asText("");

            StringBuilder sb = new StringBuilder();
            sb.append("以下为 ").append(p.label()).append(" 附近实时天气摘录（来自 Open-Meteo，仅供出行参考）：\n");
            if (!time.isBlank()) {
                sb.append("观测时间（时区 Asia/Shanghai）：").append(time).append('\n');
            }
            if (!Double.isNaN(temp)) {
                sb.append("气温约 ").append(String.format("%.1f", temp)).append(" °C");
            }
            sb.append("；天气现象：").append(wmoText(code));
            if (!Double.isNaN(rh)) {
                sb.append("；相对湿度约 ").append(String.format("%.0f", rh)).append("%");
            }
            if (!Double.isNaN(wind)) {
                sb.append("；10m 风速约 ").append(String.format("%.1f", wind)).append(" m/s");
            }
            sb.append("\n请用自然口语转述，并提醒用户以当地气象台或官方 App 为准。");
            return Optional.of(sb.toString());
        } catch (Exception ex) {
            log.warn("Open-Meteo weather failed: {}", ex.toString());
            return Optional.of("天气服务暂时不可用，请礼貌说明无法查询实时天气，可建议用户自行查看官方天气预报。");
        }
    }

    private Optional<GeoPoint> resolvePoint(String msg, ChatLocationHints hints) throws Exception {
        String explicit = hints.explicitCity();
        if (!explicit.isEmpty()) {
            return geocode(explicit);
        }
        if (hints.hasValidCoordinates()) {
            return Optional.of(new GeoPoint(hints.latitude(), hints.longitude(), "当前定位"));
        }
        Matcher m = CITY_BEFORE_WEATHER.matcher(msg.strip());
        if (m.find()) {
            String city = m.group(1).strip();
            return geocode(city);
        }
        return Optional.empty();
    }

    private Optional<GeoPoint> geocode(String name) throws Exception {
        String enc = URLEncoder.encode(name, StandardCharsets.UTF_8);
        String uri = "https://geocoding-api.open-meteo.com/v1/search?name=" + enc + "&count=1&language=zh";
        String body = http.get().uri(uri).retrieve().body(String.class);
        JsonNode root = objectMapper.readTree(body);
        JsonNode r0 = root.path("results").path(0);
        if (r0.isMissingNode()) {
            return Optional.empty();
        }
        double lat = r0.path("latitude").asDouble();
        double lon = r0.path("longitude").asDouble();
        String label = r0.path("name").asText(name);
        return Optional.of(new GeoPoint(lat, lon, label));
    }

    private static String wmoText(int code) {
        return switch (code) {
            case 0 -> "晴";
            case 1, 2, 3 -> "多云 / 阴";
            case 45, 48 -> "雾";
            case 51, 53, 55 -> "毛毛雨";
            case 61, 63, 65 -> "雨";
            case 71, 73, 75 -> "降雪";
            case 80, 81, 82 -> "阵雨";
            case 95 -> "雷暴";
            case 96, 99 -> "雷暴伴冰雹";
            default -> code >= 0 ? "代码 " + code : "未知";
        };
    }

    private record GeoPoint(double lat, double lon, String label) {
    }
}
