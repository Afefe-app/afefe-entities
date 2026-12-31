package com.ocean.afefe.entities.modules.meetings.service;

import com.ocean.afefe.entities.common.RequestContextMeta;
import com.ocean.afefe.entities.modules.auth.models.Organization;
import com.ocean.afefe.entities.modules.auth.models.User;
import com.ocean.afefe.entities.modules.calendar.model.CalendarEvent;
import com.ocean.afefe.entities.modules.calendar.repository.CalendarEventRepository;
import com.ocean.afefe.entities.modules.meetings.client.MeetingsPlatformClient;
import com.ocean.afefe.entities.modules.meetings.client.MeetingsPlatformDtos;
import com.ocean.afefe.entities.modules.trainings.models.TrainingEnrollment;
import com.ocean.afefe.entities.modules.trainings.repository.TrainingEnrollmentRepository;
import com.tensorpoint.toolkit.tpointcore.commons.HttpUtil;
import com.tensorpoint.toolkit.tpointcore.commons.ResponseCode;
import com.tensorpoint.toolkit.tpointcore.commons.TimeZone;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Schedules / joins / ends meetings for calendar sessions that have video conferencing enabled.
 */
@Service
@RequiredArgsConstructor
public class CalendarVideoMeetingService {

    private static final int MAX_INVITEES = 500;

    private final MeetingsPlatformClient meetingsPlatformClient;
    private final CalendarEventRepository calendarEventRepository;
    private final TrainingEnrollmentRepository trainingEnrollmentRepository;

    @Transactional
    public CalendarEvent ensureMeetingLinked(CalendarEvent event, Organization organization, RequestContextMeta ctx) {
        if (event == null || !event.isVideoConferencing()) {
            return event;
        }
        if (event.getMeetingId() != null) {
            return event;
        }
        MeetingsPlatformClient.ForwardedHeaders headers = forwarded(ctx);
        List<MeetingsPlatformDtos.Invitee> invitees = buildInvitees(event, organization);
        MeetingsPlatformDtos.ScheduleMeetingRequest request = MeetingsPlatformDtos.ScheduleMeetingRequest.builder()
                .title(event.getTitle())
                .description(event.getDescription())
                .type("CLASS")
                .scheduledStart(toInstant(event.getDate(), event.getFromTime(), event.getTimeZone()))
                .scheduledEnd(toInstant(event.getDate(), event.getToTime(), event.getTimeZone()))
                .timeZone(zoneId(event.getTimeZone()))
                .lobbyEnabled(false)
                .contextType("CALENDAR_EVENT")
                .contextRefId(event.getId() == null ? null : event.getId().toString())
                .invitees(invitees)
                .build();
        MeetingsPlatformDtos.MeetingData meeting = meetingsPlatformClient.schedule(request, headers);
        if (meeting == null || meeting.getId() == null) {
            throw HttpUtil.getResolvedException(ResponseCode.FAILED_MODEL, "Meetings platform did not return a meeting id");
        }
        event.setMeetingId(meeting.getId());
        return calendarEventRepository.saveAndFlush(event);
    }

    @Transactional
    public CalendarEvent syncAfterUpdate(
            CalendarEvent beforeSnapshot,
            CalendarEvent saved,
            Organization organization,
            RequestContextMeta ctx
    ) {
        if (saved == null) {
            return null;
        }
        MeetingsPlatformClient.ForwardedHeaders headers = forwarded(ctx);
        boolean isVideo = saved.isVideoConferencing();
        UUID previousMeetingId = beforeSnapshot == null ? null : beforeSnapshot.getMeetingId();

        if (!isVideo) {
            if (previousMeetingId != null || saved.getMeetingId() != null) {
                UUID meetingId = saved.getMeetingId() != null ? saved.getMeetingId() : previousMeetingId;
                try {
                    meetingsPlatformClient.cancel(meetingId,
                            MeetingsPlatformDtos.CancelMeetingRequest.builder().reason("Video conferencing disabled").build(),
                            headers);
                } catch (Exception ignored) {
                    // Keep calendar update successful even if remote cancel fails.
                }
                saved.setMeetingId(null);
                return calendarEventRepository.saveAndFlush(saved);
            }
            return saved;
        }

        if (saved.getMeetingId() == null) {
            return ensureMeetingLinked(saved, organization, ctx);
        }

        boolean timeChanged = beforeSnapshot != null && (
                !java.util.Objects.equals(beforeSnapshot.getDate(), saved.getDate())
                        || !java.util.Objects.equals(beforeSnapshot.getFromTime(), saved.getFromTime())
                        || !java.util.Objects.equals(beforeSnapshot.getToTime(), saved.getToTime())
                        || !java.util.Objects.equals(beforeSnapshot.getTimeZone(), saved.getTimeZone())
        );
        if (timeChanged) {
            meetingsPlatformClient.reschedule(
                    saved.getMeetingId(),
                    MeetingsPlatformDtos.RescheduleMeetingRequest.builder()
                            .scheduledStart(toInstant(saved.getDate(), saved.getFromTime(), saved.getTimeZone()))
                            .scheduledEnd(toInstant(saved.getDate(), saved.getToTime(), saved.getTimeZone()))
                            .timeZone(zoneId(saved.getTimeZone()))
                            .build(),
                    headers
            );
        }
        return saved;
    }

    public void cancelLinkedMeeting(CalendarEvent event, String reason, RequestContextMeta ctx) {
        if (event == null || event.getMeetingId() == null) {
            return;
        }
        try {
            meetingsPlatformClient.cancel(
                    event.getMeetingId(),
                    MeetingsPlatformDtos.CancelMeetingRequest.builder()
                            .reason(StringUtils.hasText(reason) ? reason : "Calendar event cancelled")
                            .build(),
                    forwarded(ctx)
            );
        } catch (Exception ignored) {
            // Calendar cancel still succeeds.
        }
    }

    @Transactional
    public MeetingsPlatformDtos.JoinData join(CalendarEvent event, Organization organization, RequestContextMeta ctx) {
        requireVideoSession(event);
        CalendarEvent linked = ensureMeetingLinked(event, organization, ctx);
        // Keep the caller's managed entity in sync when a meeting is created lazily.
        if (event != null && linked != null && event.getMeetingId() == null) {
            event.setMeetingId(linked.getMeetingId());
        }
        return meetingsPlatformClient.join(linked.getMeetingId(), forwarded(ctx));
    }

    public MeetingsPlatformDtos.RecordedData recordAttendance(CalendarEvent event, String type, RequestContextMeta ctx) {
        requireVideoSession(event);
        if (event.getMeetingId() == null) {
            throw HttpUtil.getResolvedException(ResponseCode.FAILED_MODEL, "No meeting is linked to this session yet");
        }
        String normalized = type == null ? "" : type.trim().toUpperCase();
        if (!"JOINED".equals(normalized) && !"LEFT".equals(normalized)) {
            throw HttpUtil.getResolvedException(ResponseCode.FAILED_MODEL, "type must be JOINED or LEFT");
        }
        return meetingsPlatformClient.recordAttendance(
                event.getMeetingId(),
                MeetingsPlatformDtos.AttendanceEventRequest.builder().type(normalized).build(),
                forwarded(ctx)
        );
    }

    public MeetingsPlatformDtos.MeetingData end(CalendarEvent event, RequestContextMeta ctx) {
        requireVideoSession(event);
        if (event.getMeetingId() == null) {
            throw HttpUtil.getResolvedException(ResponseCode.FAILED_MODEL, "No meeting is linked to this session yet");
        }
        return meetingsPlatformClient.end(event.getMeetingId(), forwarded(ctx));
    }

    private List<MeetingsPlatformDtos.Invitee> buildInvitees(CalendarEvent event, Organization organization) {
        Map<UUID, MeetingsPlatformDtos.Invitee> byUser = new LinkedHashMap<>();
        addInvitee(byUser, event.getCreatedBy());
        if (organization != null && event.getAssignedTraining() != null) {
            List<TrainingEnrollment> enrollments =
                    trainingEnrollmentRepository.findByOrgAndTraining_Id(organization, event.getAssignedTraining().getId());
            for (TrainingEnrollment enrollment : enrollments) {
                if (byUser.size() >= MAX_INVITEES) {
                    break;
                }
                addInvitee(byUser, enrollment.getUser());
            }
        }
        return new ArrayList<>(byUser.values());
    }

    private static void addInvitee(Map<UUID, MeetingsPlatformDtos.Invitee> byUser, User user) {
        if (user == null || user.getId() == null || !StringUtils.hasText(user.getEmailAddress())) {
            return;
        }
        byUser.putIfAbsent(user.getId(), MeetingsPlatformDtos.Invitee.builder()
                .userId(user.getId())
                .email(user.getEmailAddress())
                .displayName(StringUtils.hasText(user.getFullName()) ? user.getFullName() : user.getEmailAddress())
                .build());
    }

    private static void requireVideoSession(CalendarEvent event) {
        if (event == null) {
            throw HttpUtil.getResolvedException(ResponseCode.RECORD_NOT_FOUND, "Calendar event not found");
        }
        if (!event.isVideoConferencing()) {
            throw HttpUtil.getResolvedException(ResponseCode.FAILED_MODEL, "This session does not have video conferencing");
        }
    }

    private static MeetingsPlatformClient.ForwardedHeaders forwarded(RequestContextMeta ctx) {
        return MeetingsPlatformClient.ForwardedHeaders.from(ctx == null ? null : ctx.getRequestHeaders());
    }

    private static Instant toInstant(LocalDate date, LocalTime time, TimeZone timeZone) {
        if (date == null || time == null) {
            throw HttpUtil.getResolvedException(ResponseCode.FAILED_MODEL, "Session date/time is required to schedule a meeting");
        }
        return LocalDateTime.of(date, time).atZone(resolveZone(timeZone)).toInstant();
    }

    private static String zoneId(TimeZone timeZone) {
        return resolveZone(timeZone).getId();
    }

    private static ZoneId resolveZone(TimeZone timeZone) {
        if (timeZone == null || !StringUtils.hasText(timeZone.getZoneId())) {
            return ZoneId.of("UTC");
        }
        try {
            return ZoneId.of(timeZone.getZoneId());
        } catch (Exception e) {
            return ZoneId.of("UTC");
        }
    }
}
