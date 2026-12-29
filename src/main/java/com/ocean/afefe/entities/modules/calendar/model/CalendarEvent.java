package com.ocean.afefe.entities.modules.calendar.model;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.ocean.afefe.entities.common.BaseUUIDEntity;
import com.ocean.afefe.entities.modules.auth.models.User;
import com.ocean.afefe.entities.modules.contents.models.Course;
import com.ocean.afefe.entities.modules.trainings.models.Training;
import com.tensorpoint.toolkit.tpointcore.commons.Currency;
import com.tensorpoint.toolkit.tpointcore.commons.StringValues;
import com.tensorpoint.toolkit.tpointcore.commons.TimeZone;
import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.UUID;

@Getter
@Setter
@Entity
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonIgnoreProperties(ignoreUnknown = true)
public class CalendarEvent extends BaseUUIDEntity {

    @Builder.Default
    private String coverPhoto = StringValues.EMPTY_STRING;

    @Column(nullable = false)
    private LocalDate date;

    @Column(nullable = false)
    private LocalTime fromTime;

    @Column(nullable = false)
    private LocalTime toTime;

    @Column(nullable = false)
    @Enumerated(value = EnumType.STRING)
    private TimeZone timeZone;

    @ManyToOne
    private Course assignedCourse;

    @ManyToOne
    private Training assignedTraining;

    @Column(nullable = false)
    private String title;

    @Column(nullable = false)
    private String description;

    private String location;

    @Builder.Default
    @Column(nullable = false)
    private boolean eventMarker = false;
    private String eventMarkerColor;

    @Builder.Default
    @Column(nullable = false)
    private boolean addLocation = false;

    @Builder.Default
    @Column(nullable = false)
    private boolean videoConferencing = false;

    /** External meetings-platform id when {@link #videoConferencing} is enabled. */
    private UUID meetingId;

    @Column(nullable = false)
    @Enumerated(value = EnumType.STRING)
    private CalendarEventType eventType;

    @Column(nullable = false)
    @Enumerated(value = EnumType.STRING)
    private CalendarEventStatus status;

    @Builder.Default
    private BigDecimal price = BigDecimal.ZERO;

    @Enumerated(value = EnumType.STRING)
    private Currency currency;

    @ManyToOne(optional = false)
    private User createdBy;

    @ManyToOne
    private User updatedBy;

    /** SHA-256 hex of token; see {@link com.ocean.afefe.entities.modules.trainings.attendance.AttendanceTokenHasher}. */
    @Column(name = "attendance_token_hash", length = 64)
    private String attendanceTokenHash;

    /** Minutes before {@link #fromTime} when marking opens; defaults to 10 in application logic when null. */
    private Integer attendanceOpensMinutesBefore;

    @Builder.Default
    @Column(nullable = false)
    private boolean attendanceRequiresLiveLocation = false;

    /** Optional venue latitude for geofence validation (physical sessions). */
    private BigDecimal sessionLatitude;

    /** Optional venue longitude for geofence validation. */
    private BigDecimal sessionLongitude;

    /** Geofence radius in meters when lat/lng set. */
    private Integer attendanceGeofenceRadiusMeters;
}
