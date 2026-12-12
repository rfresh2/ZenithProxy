package com.zenith.feature.api.sessionserver;

import com.zenith.feature.api.Api;
import com.zenith.feature.api.sessionserver.model.*;
import org.geysermc.mcprotocollib.auth.GameProfile;

import java.net.URLEncoder;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Optional;
import java.util.UUID;

import static com.zenith.Globals.DEFAULT_LOG;
import static com.zenith.Globals.GSON;

public class SessionServerApi extends Api {
    public static final SessionServerApi INSTANCE = new SessionServerApi();

    public SessionServerApi() {
        super("https://sessionserver.mojang.com");
    }

    public Optional<SessionProfileResponse> getProfile(final UUID uuid) {
        return get("/session/minecraft/profile/" + uuid.toString(), SessionProfileResponse.class);
    }

    /**
     * @throws RuntimeException on failure to join server
     */
    public void joinServer(final UUID uuid, final String accessToken, final String authenticationDigest) {
        final JoinServerRequest request = new JoinServerRequest(uuid, accessToken, authenticationDigest);
        final HttpRequest httpRequest = buildBaseRequest("/session/minecraft/join")
            .POST(HttpRequest.BodyPublishers.ofString(GSON.toJson(request)))
            .header("Content-Type", "application/json")
            .build();
        try (var client = buildHttpClient()) {
            var response = client.send(httpRequest, HttpResponse.BodyHandlers.ofString());
            if (!(response.statusCode() == 204 || response.statusCode() == 200)) {
                if (!response.body().isEmpty()) {
                    if (response.body().startsWith("<!DOCTYPE html>")) {
                        throw new RuntimeException("Client join has been rate limited by Mojang");
                    }
                    try {
                        var errorResponse = GSON.fromJson(response.body(), JoinServerErrorResponse.class);
                        throw new RuntimeException("Failed to join server: " + errorResponse.toString());
                    } catch (final Exception e) {
                        throw new RuntimeException("Failed to join server: " + response.statusCode());
                    }
                }
                throw new RuntimeException("Failed to join server: " + response.statusCode());
            }
        } catch (Exception e) {
            throw new RuntimeException("Failed to join server", e);
        }
    }

    public Optional<GameProfile> hasJoined(final String name, final String serverId) {
        var usernameEncoded = URLEncoder.encode(name, StandardCharsets.UTF_8);
        var serverIdEncoded = URLEncoder.encode(serverId, StandardCharsets.UTF_8);
        final HttpRequest httpRequest = buildBaseRequest("/session/minecraft/hasJoined?username=" + usernameEncoded + "&serverId=" + serverIdEncoded)
            .GET()
            .build();
        try (var client = buildHttpClient()) {
            var response = client.send(httpRequest, HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() != 200) {
                if (response.body().startsWith("<!DOCTYPE html>")) {
                    DEFAULT_LOG.error("Player: {} join has been rate limited by Mojang", name);
                    return Optional.empty();
                }
                DEFAULT_LOG.error("Player: {} failed to join server. Status code: {}, Response body: {}", name, response.statusCode(), response.body());
                return Optional.empty();
            }
            return Optional.of(GSON.fromJson(response.body(), HasJoinedResponse.class).toGameProfile());
        } catch (Exception e) {
            DEFAULT_LOG.error("Failed to join server. name: {}, serverId: {}", name, serverId, e);
            return Optional.empty();
        }
    }

    public Optional<GameProfile> getProfileAndSkin(final UUID uuid) {
        final HttpRequest httpRequest = buildBaseRequest("/session/minecraft/profile/" + uuid.toString().replace("-", "") + "?unsigned=false")
            .GET()
            .build();
        try (var client = buildHttpClient()) {
            var response = client.send(httpRequest, HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() != 200) {
                DEFAULT_LOG.error("Request failed to: {} - {}", httpRequest.uri(), response.statusCode());
                return Optional.empty();
            }
            try {
                var profileAndSkin = GSON.fromJson(response.body(), MojangProfileAndSkin.class);
                var propsResponse = profileAndSkin.properties();
                var props = new ArrayList<GameProfile.Property>(propsResponse.size());
                for (var prop : propsResponse) {
                    props.add(new GameProfile.Property(prop.name(), prop.value(), prop.signature()));
                }
                var gameProfile = new GameProfile(profileAndSkin.uuid(), profileAndSkin.name());
                gameProfile.setProperties(props);
                return Optional.of(gameProfile);
            } catch (Exception e) {
                DEFAULT_LOG.error("Failed to parse response to: {} : {}", httpRequest.uri(), response.body(), e);
            }
        } catch (Exception e) {
            DEFAULT_LOG.error("Request failed to: {} - {}", httpRequest.uri(), e.getMessage());
            DEFAULT_LOG.debug("Request failed to: {}", httpRequest.uri(), e);
        }
        return Optional.empty();
    }
}
