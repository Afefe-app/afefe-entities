package com.ocean.afefe.entities.modules.meetings.client;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public final class MeetingsPlatformDtos {

    private MeetingsPlatformDtos() {}

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    @JsonIgnoreProperties(ignoreUnknown = true)
    public static class Invitee {
        private UUID userId;
        private String email;
        private String displayName;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    @JsonIgnoreProperties(ignoreUnknown = true)
    public static class ScheduleMeetingRequest {
        private String title;
        private String description;
        private String type;
        private Instant scheduledStart;
        private Instant scheduledEnd;
        private String timeZone;
        private Boolean lobbyEnabled;
        private String contextType;
        private String contextRefId;
        private List<Invitee> invitees;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    @JsonIgnoreProperties(ignoreUnknown = true)
    public static class RescheduleMeetingRequest {
        private Instant scheduledStart;
        private Instant scheduledEnd;
        private String timeZone;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    @JsonIgnoreProperties(ignoreUnknown = true)
    public static class CancelMeetingRequest {
        private String reason;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    @JsonIgnoreProperties(ignoreUnknown = true)
    public static class AttendanceEventRequest {
        private String type;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    @JsonIgnoreProperties(ignoreUnknown = true)
    public static class MeetingData {
        private UUID id;
        private String title;
        private String description;
        private String type;
        private String status;
        private Instant scheduledStart;
        private Instant scheduledEnd;
        private String timeZone;
        private UUID hostUserId;
        private String contextType;
        private String contextRefId;
        private Boolean lobbyEnabled;
        private Instant startedAt;
        private Instant endedAt;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    @JsonIgnoreProperties(ignoreUnknown = true)
    public static class JoinData {
        private String domain;
        private String roomName;
        private String jwt;
        private String url;
        private Boolean moderator;
        private Instant expiresAt;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    @JsonIgnoreProperties(ignoreUnknown = true)
    public static class RecordedData {
        private String message;
    }
}
