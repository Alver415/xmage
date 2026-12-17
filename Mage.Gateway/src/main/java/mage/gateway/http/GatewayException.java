package mage.gateway.http;

/**
 * A request the gateway refuses, with its HTTP status and a stable error code
 *
 * @author Alex Alvarez
 */
public class GatewayException extends RuntimeException {

    private final int status;
    private final String code;

    public GatewayException(int status, String code, String message) {
        super(message);
        this.status = status;
        this.code = code;
    }

    public int getStatus() {
        return status;
    }

    public String getCode() {
        return code;
    }
}
