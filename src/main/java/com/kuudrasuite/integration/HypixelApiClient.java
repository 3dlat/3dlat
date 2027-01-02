package com.kuudrasuite.integration;

import com.kuudrasuite.util.DebugLog;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Consumer;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.hypixel.data.type.ServerType;
import net.hypixel.modapi.HypixelModAPI;
import net.hypixel.modapi.packet.impl.clientbound.event.ClientboundLocationPacket;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Tracks the player's Hypixel location through the official Hypixel Mod API.
 * Read-only: it only subscribes to the location event, which the Mod API
 * itself requests from the server. No other packets are sent.
 */
public final class HypixelApiClient {
    private static final Logger LOGGER = LoggerFactory.getLogger("KuudraSuite/HypixelApi");

    private final DebugLog debugLog;
    private final List<Consumer<LocationState>> listeners = new CopyOnWriteArrayList<>();
    private volatile LocationState location = LocationState.UNKNOWN;

    public HypixelApiClient(final DebugLog debugLog) {
        this.debugLog = debugLog;
    }

    public void register() {
        try {
            final HypixelModAPI api = HypixelModAPI.getInstance();
            api.subscribeToEventPacket(ClientboundLocationPacket.class);
            api.createHandler(ClientboundLocationPacket.class, this::onLocation)
                    .onError(reason -> LOGGER.warn("Hypixel location request failed: {}", reason));
            ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> update(LocationState.UNKNOWN));
        } catch (final RuntimeException | LinkageError e) {
            LOGGER.error("Could not register with the Hypixel Mod API; location features are disabled", e);
        }
    }

    /** Called whenever the location changes, including the reset on disconnect. */
    public void addListener(final Consumer<LocationState> listener) {
        listeners.add(listener);
    }

    public LocationState location() {
        return location;
    }

    private void onLocation(final ClientboundLocationPacket packet) {
        try {
            final LocationState state = new LocationState(
                    packet.getServerName(),
                    packet.getServerType().map(ServerType::name).orElse(""),
                    packet.getLobbyName().orElse(""),
                    packet.getMode().orElse(""),
                    packet.getMap().orElse(""));
            debugLog.write("location", packet.toString());
            update(state);
        } catch (final RuntimeException e) {
            LOGGER.error("Error handling Hypixel location packet", e);
        }
    }

    private void update(final LocationState state) {
        location = state;
        for (final Consumer<LocationState> listener : listeners) {
            try {
                listener.accept(state);
            } catch (final RuntimeException e) {
                LOGGER.error("Location listener failed", e);
            }
        }
    }
}
