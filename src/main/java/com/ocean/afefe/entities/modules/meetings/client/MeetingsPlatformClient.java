package com.ocean.afefe.entities.modules.meetings.client;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.ocean.afefe.entities.modules.meetings.MeetingsPlatformProperties;
import com.tensorpoint.toolkit.tpointcore.commons.HttpUtil;
import com.tensorpoint.toolkit.tpointcore.commons.ResponseCode;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;
import org.springframework.web.client.RestTemplate;

import java.time.Duration;
import java.util.Map;
import java.util.UUID;

@Component
@RequiredArgsConstructor
@Slf4j
public class MeetingsPlatformClient {

    public static final String HEADER_CHANNEL_ID = "Channel-id";
    public static final String HEADER_CHANNEL_SECRET = "Channel-secret";
    public static final String DEFAULT_CHANNEL_VALUE = "Test";

    private final ObjectMapper objectMapper;
    private final MeetingsPlatformProperties properties;

    public record ForwardedHeaders(String authorization, String channelId, String channelSecret) {
        public static ForwardedHeaders from(Map<String, String> requestHeaders) {
            return new ForwardedHeaders(
                    extractAuthorization(requestHeaders),
                    extractHeader(requestHeaders, HEADER_CHANNEL_ID, DEFAULT_CHANNEL_VALUE),
                    extractHeader(requestHeaders, HEADER_CHANNEL_SECRET, DEFAULT_CHANNEL_VALUE)
            );
        }
    }

    public MeetingsPlatformDtos.MeetingData schedule(MeetingsPlatformDtos.ScheduleMeetingRequest request, ForwardedHeaders forwarded) {
        return post("/meetings", request, forwarded, MeetingsPlatformDtos.MeetingData.class);
    }

    public MeetingsPlatformDtos.MeetingData reschedule(UUID meetingId, MeetingsPlatformDtos.RescheduleMeetingRequest request, ForwardedHeaders forwarded) {
        return post("/meetings/" + meetingId + "/reschedule", request, forwarded, MeetingsPlatformDtos.MeetingData.class);
    }

    public MeetingsPlatformDtos.MeetingData cancel(UUID meetingId, MeetingsPlatformDtos.CancelMeetingRequest request, ForwardedHeaders forwarded) {
        return post("/meetings/" + meetingId + "/cancel", request, forwarded, MeetingsPlatformDtos.MeetingData.class);
    }

    public MeetingsPlatformDtos.MeetingData end(UUID meetingId, ForwardedHeaders forwarded) {
        return post("/meetings/" + meetingId + "/end", null, forwarded, MeetingsPlatformDtos.MeetingData.class);
    }

    public MeetingsPlatformDtos.JoinData join(UUID meetingId, ForwardedHeaders forwarded) {
        return post("/meetings/" + meetingId + "/join", null, forwarded, MeetingsPlatformDtos.JoinData.class);
    }

    public MeetingsPlatformDtos.RecordedData recordAttendance(
            UUID meetingId,
            MeetingsPlatformDtos.AttendanceEventRequest request,
            ForwardedHeaders forwarded
    ) {
        return post("/meetings/" + meetingId + "/attendance/events", request, forwarded, MeetingsPlatformDtos.RecordedData.class);
    }

    private <T> T post(String path, Object body, ForwardedHeaders forwarded, Class<T> type) {
        try {
            ForwardedHeaders headersIn = forwarded == null
                    ? new ForwardedHeaders(null, DEFAULT_CHANNEL_VALUE, DEFAULT_CHANNEL_VALUE)
                    : forwarded;
            try {
                log.info("Request body: {}", objectMapper.writeValueAsString(body));
                log.info("Authorization header is ::: {}", headersIn.authorization());
            } catch (JsonProcessingException e) {
                log.error("Unable to serialize request body for logging", e);
            }
            String url = trimTrailingSlash(properties.getBaseUrl()) + path;
            HttpHeaders headers = new HttpHeaders();
            headers.setContentType(MediaType.APPLICATION_JSON);
            headers.setAccept(java.util.List.of(MediaType.APPLICATION_JSON));
            if (StringUtils.hasText(headersIn.authorization())) {
                headers.set(HttpHeaders.AUTHORIZATION, headersIn.authorization());
            }
            headers.set(HEADER_CHANNEL_ID,
                    StringUtils.hasText(headersIn.channelId()) ? headersIn.channelId() : DEFAULT_CHANNEL_VALUE);
            headers.set(HEADER_CHANNEL_SECRET,
                    StringUtils.hasText(headersIn.channelSecret()) ? headersIn.channelSecret() : DEFAULT_CHANNEL_VALUE);
            HttpEntity<?> entity = body == null ? new HttpEntity<>(headers) : new HttpEntity<>(body, headers);
            ResponseEntity<String> response = restTemplate().exchange(url, HttpMethod.POST, entity, String.class);
            JsonNode root = objectMapper.readTree(response.getBody());
            assertSuccessfulEnvelope(root);
            JsonNode data = resolvePayloadNode(root);
            if (data == null || data.isNull() || data.isMissingNode()) {
                throw HttpUtil.getResolvedException(ResponseCode.FAILED_MODEL, "Meetings platform returned empty responseData");
            }
            return objectMapper.treeToValue(data, type);
        } catch (Exception e) {
            throw HttpUtil.getResolvedException(e);
        }
    }

    public static String extractAuthorization(Map<String, String> requestHeaders) {
        return extractHeader(requestHeaders, HttpHeaders.AUTHORIZATION, null);
    }

    public static String extractHeader(Map<String, String> requestHeaders, String headerName, String defaultValue) {
        if (requestHeaders == null || requestHeaders.isEmpty() || !StringUtils.hasText(headerName)) {
            return defaultValue;
        }
        for (Map.Entry<String, String> entry : requestHeaders.entrySet()) {
            if (entry.getKey() != null && headerName.equalsIgnoreCase(entry.getKey()) && StringUtils.hasText(entry.getValue())) {
                return entry.getValue();
            }
        }
        return defaultValue;
    }

    private RestTemplate restTemplate() {
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(Duration.ofMillis(Math.max(1, properties.getConnectTimeoutMs())));
        factory.setReadTimeout(Duration.ofMillis(Math.max(1, properties.getReadTimeoutMs())));
        return new RestTemplate(factory);
    }

    private static String trimTrailingSlash(String baseUrl) {
        if (!StringUtils.hasText(baseUrl)) {
            throw HttpUtil.getResolvedException(ResponseCode.FAILED_MODEL, "integration.meetings.base-url is not configured");
        }
        return baseUrl.endsWith("/") ? baseUrl.substring(0, baseUrl.length() - 1) : baseUrl;
    }

    private static JsonNode resolvePayloadNode(JsonNode root) {
        JsonNode data = root.path("responseData");
        if (data.isMissingNode() || data.isNull()) {
            data = root.path("data");
        }
        return data;
    }

    private static void assertSuccessfulEnvelope(JsonNode root) {
        String responseCode = root.path("responseCode").asText(null);
        if (responseCode != null && !"00".equals(responseCode) && !"0".equals(responseCode)
                && !"SUCCESS".equalsIgnoreCase(responseCode)) {
            String message = root.path("responseMessage").asText("Meetings platform request failed");
            throw HttpUtil.getResolvedException(ResponseCode.FAILED_MODEL, message);
        }
        // Some APIs use HTTP success without responseCode
        if (responseCode == null) {
            JsonNode errors = root.path("errors");
            if (errors.isArray() && !errors.isEmpty()) {
                throw HttpUtil.getResolvedException(ResponseCode.FAILED_MODEL, errors.toString());
            }
        }
    }
}
