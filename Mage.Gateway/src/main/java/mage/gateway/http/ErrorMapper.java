package mage.gateway.http;

import mage.MageException;
import mage.gateway.session.EventsGoneException;
import mage.gateway.session.GatewaySession;
import mage.gateway.session.SessionRegistry;
import mage.remote.MageRemoteException;
import mage.remote.MageVersionException;

import java.util.Collections;
import java.util.List;

/**
 * The one table from failures to HTTP statuses and error codes. Unexpected failures get a generic message; their
 * details go to the log only.
 *
 * @author Alex Alvarez
 */
public final class ErrorMapper {

    /**
     * An error response: {@code {code, message, messages}}
     */
    public static final class Error {

        private final transient int status;
        private final String code;
        private final String message;
        private final List<String> messages;

        Error(int status, String code, String message, List<String> messages) {
            this.status = status;
            this.code = code;
            this.message = message;
            this.messages = messages;
        }

        public int getStatus() {
            return status;
        }

        public String getCode() {
            return code;
        }

        public String getMessage() {
            return message;
        }

        public List<String> getMessages() {
            return messages;
        }

        public boolean isUnexpected() {
            return status >= 500 && "internal_error".equals(code);
        }
    }

    private ErrorMapper() {
    }

    public static Error map(Throwable failure) {
        List<String> messages = Collections.emptyList();
        Throwable cause = failure;
        if (failure instanceof GatewaySession.CommandFailedException) {
            messages = ((GatewaySession.CommandFailedException) failure).getMessages();
            cause = failure.getCause();
        }
        if (cause instanceof GatewayException) {
            GatewayException refused = (GatewayException) cause;
            return new Error(refused.getStatus(), refused.getCode(), refused.getMessage(), messages);
        }
        if (cause instanceof IllegalArgumentException) {
            return new Error(400, "bad_request", cause.getMessage(), messages);
        }
        if (cause instanceof EventsGoneException) {
            return new Error(410, "events_gone", cause.getMessage(), messages);
        }
        if (cause instanceof SessionRegistry.TooManySessionsException) {
            return new Error(503, "too_many_sessions", cause.getMessage(), messages);
        }
        if (cause instanceof SessionRegistry.ConnectFailedException) {
            return new Error(502, "connect_failed", cause.getMessage(), messages);
        }
        if (cause instanceof MageVersionException) {
            return new Error(502, "version_mismatch", cause.getMessage(), messages);
        }
        if (cause instanceof MageException || cause instanceof MageRemoteException) {
            return new Error(502, "xmage_error", cause.getMessage(), messages);
        }
        return new Error(500, "internal_error", "The gateway failed; see its log", messages);
    }
}
