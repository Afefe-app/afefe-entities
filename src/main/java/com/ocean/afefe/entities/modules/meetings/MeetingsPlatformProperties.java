package com.ocean.afefe.entities.modules.meetings;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;

@Data
@ConfigurationProperties(prefix = "integration.meetings")
public class MeetingsPlatformProperties {

    /** Base URL of the meetings platform (no trailing slash). */
    private String baseUrl = "https://meet-dev-api.afefe.com";

    private int connectTimeoutMs = 5_000;

    private int readTimeoutMs = 20_000;
}
