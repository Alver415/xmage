package mage.gateway.http;

import mage.MageException;
import mage.gateway.session.EventsGoneException;
import mage.gateway.session.SessionRegistry;
import mage.remote.MageRemoteException;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * @author Alex Alvarez
 */
public class ErrorMapperTest {

    private static void assertMaps(Throwable failure, int status, String code) {
        ErrorMapper.Error error = ErrorMapper.map(failure);
        assertThat(error.getStatus()).isEqualTo(status);
        assertThat(error.getCode()).isEqualTo(code);
    }

    @Test
    public void mapsEachFailureToOneStatusAndCode() {
        assertMaps(new GatewayException(404, "unknown_session", "gone"), 404, "unknown_session");
        assertMaps(new IllegalArgumentException("Missing argument 'x'"), 400, "bad_request");
        assertMaps(new EventsGoneException(1, 5), 410, "events_gone");
        assertMaps(new SessionRegistry.TooManySessionsException(3), 503, "too_many_sessions");
        assertMaps(new SessionRegistry.ConnectFailedException("refused"), 502, "connect_failed");
        assertMaps(new MageException("server said no"), 502, "xmage_error");
        assertMaps(new MageRemoteException(), 502, "xmage_error");
    }

    @Test
    public void hidesTheDetailsOfUnexpectedFailures() {
        ErrorMapper.Error error = ErrorMapper.map(new NullPointerException("secret internals"));
        assertThat(error.getStatus()).isEqualTo(500);
        assertThat(error.isUnexpected()).isTrue();
        assertThat(error.getMessage()).doesNotContain("secret");
    }
}
