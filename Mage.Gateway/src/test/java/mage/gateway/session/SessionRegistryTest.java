package mage.gateway.session;

import mage.gateway.FakeXmage;
import mage.gateway.GatewayConfig;
import mage.gateway.json.GatewayJson;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * @author Alex Alvarez
 */
public class SessionRegistryTest {

    private final FakeXmage xmage = new FakeXmage();
    private SessionRegistry registry;

    private SessionRegistry registry(GatewayConfig.Builder config) {
        registry = new SessionRegistry(config.build(), GatewayJson.create(), xmage::create);
        return registry;
    }

    private static SessionRegistry.ConnectRequest login(String username) {
        return new SessionRegistry.ConnectRequest(null, null, username, null, null);
    }

    @AfterEach
    public void close() {
        if (registry != null) {
            registry.close();
        }
    }

    @Test
    public void closesSessionsLeftIdleAndPingsTheOthers() throws Exception {
        SessionRegistry sessions = registry(GatewayConfig.builder().idleTimeoutSeconds(1));
        GatewaySession idle = sessions.open(login("idle"));
        GatewaySession streaming = sessions.open(login("streaming"));
        streaming.streamOpened();

        Thread.sleep(1100);
        sessions.upkeep();

        assertThat(sessions.get(idle.getId())).isNull();
        assertThat(idle.isClosed()).isTrue();
        assertThat(idle.getEvents().isClosed()).isTrue();
        assertThat(sessions.get(streaming.getId())).isSameAs(streaming);
        assertThat(xmage.calls).contains("connectStop", "ping");
    }

    @Test
    public void refusesSessionsBeyondTheLimit() throws Exception {
        SessionRegistry sessions = registry(GatewayConfig.builder().maxSessions(1));
        GatewaySession first = sessions.open(login("first"));
        assertThatThrownBy(() -> sessions.open(login("second"))).isInstanceOf(SessionRegistry.TooManySessionsException.class);

        assertThat(sessions.close(first.getId())).isTrue();
        assertThat(sessions.close(first.getId())).isFalse();
        assertThat(sessions.open(login("second"))).isNotNull();
    }

    @Test
    public void needsAUsername() {
        SessionRegistry sessions = registry(GatewayConfig.builder());
        assertThatThrownBy(() -> sessions.open(login(" "))).isInstanceOf(IllegalArgumentException.class);
        assertThat(xmage.calls).isEmpty();
    }
}
