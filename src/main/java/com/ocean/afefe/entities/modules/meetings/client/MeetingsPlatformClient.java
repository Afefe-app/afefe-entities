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

    private final ObjectMapper objectMapper;
    private final MeetingsPlatformProperties properties;

    public MeetingsPlatformDtos.MeetingData schedule(MeetingsPlatformDtos.ScheduleMeetingRequest request, String authorizationHeader) {
        return post("/meetings", request, authorizationHeader, MeetingsPlatformDtos.MeetingData.class);
    }

    public MeetingsPlatformDtos.MeetingData reschedule(UUID meetingId, MeetingsPlatformDtos.RescheduleMeetingRequest request, String authorizationHeader) {
        return post("/meetings/" + meetingId + "/reschedule", request, authorizationHeader, MeetingsPlatformDtos.MeetingData.class);
    }

    public MeetingsPlatformDtos.MeetingData cancel(UUID meetingId, MeetingsPlatformDtos.CancelMeetingRequest request, String authorizationHeader) {
        return post("/meetings/" + meetingId + "/cancel", request, authorizationHeader, MeetingsPlatformDtos.MeetingData.class);
    }

    public MeetingsPlatformDtos.MeetingData end(UUID meetingId, String authorizationHeader) {
        return post("/meetings/" + meetingId + "/end", null, authorizationHeader, MeetingsPlatformDtos.MeetingData.class);
    }

    public MeetingsPlatformDtos.JoinData join(UUID meetingId, String authorizationHeader) {
        return post("/meetings/" + meetingId + "/join", null, authorizationHeader, MeetingsPlatformDtos.JoinData.class);
    }

    public MeetingsPlatformDtos.RecordedData recordAttendance(
            UUID meetingId,
            MeetingsPlatformDtos.AttendanceEventRequest request,
            String authorizationHeader
    ) {
        return post("/meetings/" + meetingId + "/attendance/events", request, authorizationHeader, MeetingsPlatformDtos.RecordedData.class);
    }

    private <T> T post(String path, Object body, String authorizationHeader, Class<T> type) {
        try {
            try {
                log.info("Request body: {}", objectMapper.writeValueAsString(body));
                log.info("Authorization header is ::: {}", authorizationHeader);
            } catch (JsonProcessingException e) {
                log.error("Unable to serialize request body for logging", e);
            }
            String url = trimTrailingSlash(properties.getBaseUrl()) + path;
            HttpHeaders headers = new HttpHeaders();
            headers.setContentType(MediaType.APPLICATION_JSON);
            headers.setAccept(java.util.List.of(MediaType.APPLICATION_JSON));
            if (StringUtils.hasText(authorizationHeader)) {
                headers.set(HttpHeaders.AUTHORIZATION, authorizationHeader);
            }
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
        if (requestHeaders == null || requestHeaders.isEmpty()) {
            return null;
        }
        for (Map.Entry<String, String> entry : requestHeaders.entrySet()) {
            if (entry.getKey() != null && HttpHeaders.AUTHORIZATION.equalsIgnoreCase(entry.getKey())) {
                return entry.getValue();
            }
        }
        // Some extractors lower-case keys
        String lower = requestHeaders.get("authorization");
        if (StringUtils.hasText(lower)) {
            return lower;
        }
        String upper = requestHeaders.get(HttpHeaders.AUTHORIZATION);
        return StringUtils.hasText(upper) ? upper : null;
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
