package mage.gateway.standalone;

import mage.gateway.GatewayConfig;

/**
 * Exposes the standalone launcher's argument parsing to tests in other packages
 *
 * @author Alex Alvarez
 */
public final class MainTestAccess {

    private MainTestAccess() {
    }

    public static GatewayConfig parse(String[] args, String token) {
        return Main.parse(args, token);
    }
}
