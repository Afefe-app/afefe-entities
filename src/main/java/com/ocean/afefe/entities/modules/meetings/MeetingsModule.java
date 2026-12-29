package com.ocean.afefe.entities.modules.meetings;

import com.ocean.afefe.entities.modules.meetings.client.MeetingsPlatformClient;
import com.ocean.afefe.entities.modules.meetings.service.CalendarVideoMeetingService;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;

@Configuration
@EnableConfigurationProperties(MeetingsPlatformProperties.class)
@Import({
        MeetingsPlatformClient.class,
        CalendarVideoMeetingService.class
})
public class MeetingsModule {
}
