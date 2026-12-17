package mage.gateway;

import mage.gateway.standalone.MainTestAccess;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * @author Alex Alvarez
 */
public class GatewayConfigTest {

    @Test
    public void bindsToLoopbackByDefaultAndNeedsATokenBeyondIt() {
        GatewayConfig defaults = GatewayConfig.builder().build();
        assertThat(defaults.getBindAddress()).isEqualTo("127.0.0.1");
        assertThat(defaults.getPort()).isEqualTo(GatewayConfig.DEFAULT_PORT);
        assertThat(defaults.isLoopbackOnly()).isTrue();
        assertThat(defaults.getToken()).isEmpty();

        assertThatThrownBy(() -> GatewayConfig.builder().bindAddress("0.0.0.0").build())
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("needs a token");
        GatewayConfig open = GatewayConfig.builder().bindAddress("0.0.0.0").token("t").build();
        assertThat(open.isLoopbackOnly()).isFalse();
        assertThat(open.toString()).contains("token=set").doesNotContain("=t,");
    }

    @Test
    public void standaloneArgumentsBuildTheConfig() {
        GatewayConfig config = MainTestAccess.parse(new String[]{"--server", "xmage.example:17171", "--port", "18000",
                "--origin", "http://localhost:5173"}, null);
        assertThat(config.getServerHost()).isEqualTo("xmage.example");
        assertThat(config.getServerPort()).isEqualTo(17171);
        assertThat(config.getPort()).isEqualTo(18000);
        assertThat(config.getAllowedOrigins()).containsExactly("http://localhost:5173");

        assertThatThrownBy(() -> MainTestAccess.parse(new String[]{"--server", "nohost"}, null))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> MainTestAccess.parse(new String[]{"--bind", "0.0.0.0"}, ""))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("token");
        assertThat(MainTestAccess.parse(new String[]{"--bind", "0.0.0.0"}, "t").isLoopbackOnly()).isFalse();
    }

    @Test
    public void localStartsItsOwnServerInsteadOfNamingOne() {
        assertThat(MainTestAccess.local(new String[]{"--local", "--port", "18000"})).isTrue();
        assertThat(MainTestAccess.parse(new String[]{"--local", "--port", "18000"}, null).getPort()).isEqualTo(18000);
        assertThat(MainTestAccess.local(new String[]{"--server", "xmage.example:17171"})).isFalse();
        assertThatThrownBy(() -> MainTestAccess.local(new String[]{"--local", "--server", "xmage.example:17171"}))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("--local");
    }
}
