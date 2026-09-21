package com.mentormarketplace.calendar.client;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.mentormarketplace.common.exception.BadRequestException;
import com.mentormarketplace.config.GoogleOAuthProperties;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;

/**
 * Google OAuth + Calendar API v3 client.
 * Tokens and authorization codes are never written to logs.
 */
@Component
public class HttpGoogleCalendarClient implements GoogleCalendarClient {

    private static final Logger log = LoggerFactory.getLogger(HttpGoogleCalendarClient.class);

    private static final String TOKEN_URL = "https://oauth2.googleapis.com/token";
    private static final String TOKENINFO_URL = "https://oauth2.googleapis.com/tokeninfo";
    private static final String CALENDAR_BASE = "https://www.googleapis.com/calendar/v3";

    private final GoogleOAuthProperties properties;
    private final ObjectMapper objectMapper;
    private final HttpClient httpClient;

    public HttpGoogleCalendarClient(GoogleOAuthProperties properties, ObjectMapper objectMapper) {
        this.properties = properties;
        this.objectMapper = objectMapper;
        this.httpClient = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(15))
                .build();
    }

    @Override
    public TokenResponse exchangeAuthorizationCode(String code, String redirectUri) {
        String body = form(
                "code", code,
                "client_id", properties.clientId(),
                "client_secret", properties.clientSecret(),
                "redirect_uri", redirectUri,
                "grant_type", "authorization_code"
        );
        JsonNode json = postForm(TOKEN_URL, body, "token exchange");
        return parseTokenResponse(json, true);
    }

    @Override
    public TokenResponse refreshAccessToken(String refreshToken) {
        String body = form(
                "refresh_token", refreshToken,
                "client_id", properties.clientId(),
                "client_secret", properties.clientSecret(),
                "grant_type", "refresh_token"
        );
        JsonNode json = postForm(TOKEN_URL, body, "token refresh");
        return parseTokenResponse(json, false);
    }

    @Override
    public TokenUserInfo fetchUserInfo(String accessToken) {
        URI uri = URI.create(TOKENINFO_URL + "?access_token=" + urlEncode(accessToken));
        JsonNode json = getJson(uri, null, "tokeninfo");
        String sub = text(json, "sub");
        if (sub == null || sub.isBlank()) {
            throw new BadRequestException("Google tokeninfo did not return subject");
        }
        return new TokenUserInfo(sub, text(json, "email"));
    }

    @Override
    public FreeBusyResponse queryFreeBusy(String accessToken, String calendarId, Instant timeMin, Instant timeMax) {
        ObjectNode root = objectMapper.createObjectNode();
        root.put("timeMin", timeMin.toString());
        root.put("timeMax", timeMax.toString());
        ArrayNode items = root.putArray("items");
        items.addObject().put("id", calendarId);

        JsonNode json = postJson(
                URI.create(CALENDAR_BASE + "/freeBusy"),
                accessToken,
                root,
                "freeBusy"
        );

        List<BusyPeriod> busy = new ArrayList<>();
        JsonNode calendars = json.path("calendars").path(calendarId).path("busy");
        if (calendars.isArray()) {
            for (JsonNode period : calendars) {
                Instant start = Instant.parse(period.path("start").asText());
                Instant end = Instant.parse(period.path("end").asText());
                busy.add(new BusyPeriod(start, end));
            }
        }
        return new FreeBusyResponse(List.copyOf(busy));
    }

    @Override
    public CalendarEventResponse insertEvent(
            String accessToken,
            String calendarId,
            CalendarEventRequest request,
            boolean createConference
    ) {
        ObjectNode body = buildEventBody(request, createConference);
        String path = CALENDAR_BASE + "/calendars/" + urlEncode(calendarId)
                + "/events?conferenceDataVersion=1&sendUpdates=all";
        JsonNode json = postJson(URI.create(path), accessToken, body, "events.insert");
        return parseEvent(json);
    }

    @Override
    public CalendarEventResponse updateEvent(
            String accessToken,
            String calendarId,
            String eventId,
            CalendarEventRequest request,
            boolean preserveConference
    ) {
        ObjectNode body = buildEventBody(request, false);
        if (preserveConference) {
            // Do not send conferenceData — preserves existing Meet conference.
            body.remove("conferenceData");
        }
        String path = CALENDAR_BASE + "/calendars/" + urlEncode(calendarId)
                + "/events/" + urlEncode(eventId)
                + "?conferenceDataVersion=1&sendUpdates=all";
        JsonNode json = patchJson(URI.create(path), accessToken, body, "events.patch");
        return parseEvent(json);
    }

    @Override
    public CalendarEventResponse getEvent(String accessToken, String calendarId, String eventId) {
        String path = CALENDAR_BASE + "/calendars/" + urlEncode(calendarId)
                + "/events/" + urlEncode(eventId);
        JsonNode json = getJson(URI.create(path), accessToken, "events.get");
        return parseEvent(json);
    }

    @Override
    public void cancelEvent(String accessToken, String calendarId, String eventId) {
        String path = CALENDAR_BASE + "/calendars/" + urlEncode(calendarId)
                + "/events/" + urlEncode(eventId)
                + "?sendUpdates=all";
        delete(URI.create(path), accessToken, "events.delete");
    }

    private ObjectNode buildEventBody(CalendarEventRequest request, boolean createConference) {
        ObjectNode body = objectMapper.createObjectNode();
        body.put("summary", request.summary());
        if (request.description() != null) {
            body.put("description", request.description());
        }
        ObjectNode start = body.putObject("start");
        start.put("dateTime", request.start().toString());
        if (request.timeZone() != null) {
            start.put("timeZone", request.timeZone());
        }
        ObjectNode end = body.putObject("end");
        end.put("dateTime", request.end().toString());
        if (request.timeZone() != null) {
            end.put("timeZone", request.timeZone());
        }

        ArrayNode attendees = body.putArray("attendees");
        if (request.mentorEmail() != null && !request.mentorEmail().isBlank()) {
            ObjectNode mentor = attendees.addObject();
            mentor.put("email", request.mentorEmail());
            mentor.put("organizer", true);
            mentor.put("responseStatus", "accepted");
        }
        if (request.menteeEmail() != null && !request.menteeEmail().isBlank()) {
            ObjectNode mentee = attendees.addObject();
            mentee.put("email", request.menteeEmail());
        }

        ArrayNode overrides = objectMapper.createArrayNode();
        overrides.addObject().put("method", "popup").put("minutes", 24 * 60);
        overrides.addObject().put("method", "popup").put("minutes", 10);
        body.putObject("reminders").put("useDefault", false).set("overrides", overrides);

        if (createConference) {
            ObjectNode conferenceData = body.putObject("conferenceData");
            ObjectNode createRequest = conferenceData.putObject("createRequest");
            createRequest.put("requestId", request.meetRequestId());
            createRequest.putObject("conferenceSolutionKey").put("type", "hangoutsMeet");
        }
        return body;
    }

    private CalendarEventResponse parseEvent(JsonNode json) {
        String eventId = text(json, "id");
        String htmlLink = text(json, "htmlLink");
        String hangoutLink = text(json, "hangoutLink");

        String conferenceId = null;
        String conferenceStatus = null;
        String meetJoinUrl = hangoutLink;

        JsonNode conferenceData = json.path("conferenceData");
        if (!conferenceData.isMissingNode()) {
            conferenceId = text(conferenceData, "conferenceId");
            JsonNode entryPoints = conferenceData.path("entryPoints");
            if (entryPoints.isArray()) {
                for (JsonNode ep : entryPoints) {
                    if ("video".equalsIgnoreCase(text(ep, "entryPointType"))) {
                        String uri = text(ep, "uri");
                        if (uri != null && !uri.isBlank()) {
                            meetJoinUrl = uri;
                        }
                    }
                }
            }
            JsonNode status = conferenceData.path("createRequest").path("status").path("statusCode");
            if (!status.isMissingNode()) {
                conferenceStatus = status.asText();
            }
        }

        return new CalendarEventResponse(eventId, htmlLink, hangoutLink, conferenceId, conferenceStatus, meetJoinUrl);
    }

    private TokenResponse parseTokenResponse(JsonNode json, boolean requireRefresh) {
        String access = text(json, "access_token");
        String refresh = text(json, "refresh_token");
        if (access == null || access.isBlank()) {
            throw new BadRequestException("Google token response missing access_token");
        }
        if (requireRefresh && (refresh == null || refresh.isBlank())) {
            // Incremental re-auth may omit refresh_token if previously granted; caller handles.
            log.warn("Google token response did not include a refresh_token");
        }
        int expiresIn = json.path("expires_in").asInt(3600);
        Instant expiresAt = Instant.now().plusSeconds(Math.max(60, expiresIn - 60L));
        return new TokenResponse(access, refresh, expiresAt, text(json, "scope"), text(json, "id_token"));
    }

    private JsonNode postForm(String url, String body, String operation) {
        try {
            HttpRequest request = HttpRequest.newBuilder(URI.create(url))
                    .timeout(Duration.ofSeconds(30))
                    .header("Content-Type", "application/x-www-form-urlencoded")
                    .POST(HttpRequest.BodyPublishers.ofString(body))
                    .build();
            HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
            return parseResponse(response, operation);
        } catch (ResponseStatusException | BadRequestException e) {
            throw e;
        } catch (Exception e) {
            log.error("Google {} failed: {}", operation, e.getClass().getSimpleName());
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "Google Calendar request failed");
        }
    }

    private JsonNode postJson(URI uri, String accessToken, ObjectNode body, String operation) {
        return sendJson("POST", uri, accessToken, body, operation);
    }

    private JsonNode patchJson(URI uri, String accessToken, ObjectNode body, String operation) {
        return sendJson("PATCH", uri, accessToken, body, operation);
    }

    private JsonNode sendJson(String method, URI uri, String accessToken, ObjectNode body, String operation) {
        try {
            HttpRequest.Builder builder = HttpRequest.newBuilder(uri)
                    .timeout(Duration.ofSeconds(30))
                    .header("Authorization", "Bearer " + accessToken)
                    .header("Content-Type", "application/json");
            String json = objectMapper.writeValueAsString(body);
            if ("PATCH".equals(method)) {
                builder.method("PATCH", HttpRequest.BodyPublishers.ofString(json));
            } else {
                builder.POST(HttpRequest.BodyPublishers.ofString(json));
            }
            HttpResponse<String> response = httpClient.send(builder.build(), HttpResponse.BodyHandlers.ofString());
            return parseResponse(response, operation);
        } catch (ResponseStatusException | BadRequestException e) {
            throw e;
        } catch (Exception e) {
            log.error("Google {} failed: {}", operation, e.getClass().getSimpleName());
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "Google Calendar request failed");
        }
    }

    private JsonNode getJson(URI uri, String accessToken, String operation) {
        try {
            HttpRequest.Builder builder = HttpRequest.newBuilder(uri)
                    .timeout(Duration.ofSeconds(30))
                    .GET();
            if (accessToken != null) {
                builder.header("Authorization", "Bearer " + accessToken);
            }
            HttpResponse<String> response = httpClient.send(builder.build(), HttpResponse.BodyHandlers.ofString());
            return parseResponse(response, operation);
        } catch (ResponseStatusException | BadRequestException e) {
            throw e;
        } catch (Exception e) {
            log.error("Google {} failed: {}", operation, e.getClass().getSimpleName());
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "Google Calendar request failed");
        }
    }

    private void delete(URI uri, String accessToken, String operation) {
        try {
            HttpRequest request = HttpRequest.newBuilder(uri)
                    .timeout(Duration.ofSeconds(30))
                    .header("Authorization", "Bearer " + accessToken)
                    .DELETE()
                    .build();
            HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() == 404 || response.statusCode() == 410) {
                return;
            }
            if (response.statusCode() >= 200 && response.statusCode() < 300) {
                return;
            }
            throw mapError(response.statusCode(), response.body(), operation);
        } catch (ResponseStatusException | BadRequestException e) {
            throw e;
        } catch (Exception e) {
            log.error("Google {} failed: {}", operation, e.getClass().getSimpleName());
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "Google Calendar request failed");
        }
    }

    private JsonNode parseResponse(HttpResponse<String> response, String operation) throws Exception {
        int status = response.statusCode();
        String body = response.body() == null ? "" : response.body();
        if (status >= 200 && status < 300) {
            if (body.isBlank()) {
                return objectMapper.createObjectNode();
            }
            return objectMapper.readTree(body);
        }
        throw mapError(status, body, operation);
    }

    private RuntimeException mapError(int status, String body, String operation) {
        String googleError = extractGoogleError(body);
        log.warn("Google {} HTTP {} error={}", operation, status, googleError);
        if (status == 401 || status == 403) {
            return new GoogleAuthRevokedException(
                    googleError != null ? googleError : "Google Calendar authorization revoked or expired");
        }
        if (status == 409) {
            return new BadRequestException(
                    googleError != null ? googleError : "Google Calendar conflict");
        }
        return new ResponseStatusException(
                HttpStatus.BAD_GATEWAY,
                googleError != null ? googleError : "Google Calendar request failed"
        );
    }

    private String extractGoogleError(String body) {
        if (body == null || body.isBlank()) {
            return null;
        }
        try {
            JsonNode node = objectMapper.readTree(body);
            String message = text(node.path("error"), "message");
            if (message != null) {
                return message;
            }
            if (node.path("error").isTextual()) {
                return node.path("error").asText();
            }
            return text(node, "error_description");
        } catch (Exception ignored) {
            return null;
        }
    }

    private static String form(String... kv) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < kv.length; i += 2) {
            if (i > 0) {
                sb.append('&');
            }
            sb.append(urlEncode(kv[i])).append('=').append(urlEncode(Objects.toString(kv[i + 1], "")));
        }
        return sb.toString();
    }

    private static String urlEncode(String value) {
        return URLEncoder.encode(value, StandardCharsets.UTF_8);
    }

    private static String text(JsonNode node, String field) {
        JsonNode v = node.get(field);
        if (v == null || v.isNull()) {
            return null;
        }
        String s = v.asText();
        return s == null || s.isBlank() ? null : s;
    }
}
