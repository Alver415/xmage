package mage.gateway;

import mage.interfaces.MageClient;
import mage.remote.Session;

import java.lang.reflect.InvocationHandler;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * A stand-in for XMage's client Session in tests: records calls, accepts or refuses logins, and lets a test push
 * callbacks through the session's MageClient as the server would
 *
 * @author Alex Alvarez
 */
public final class FakeXmage implements InvocationHandler {

    public static final UUID MAIN_ROOM = new UUID(7, 7);

    public final List<String> calls = new CopyOnWriteArrayList<>();
    public final Map<String, Object[]> arguments = new ConcurrentHashMap<>();
    public volatile boolean acceptLogins = true;
    public volatile MageClient client;

    public Session create(MageClient client) {
        this.client = client;
        return (Session) Proxy.newProxyInstance(Session.class.getClassLoader(), new Class<?>[]{Session.class}, this);
    }

    public Object[] last(String method) {
        return arguments.get(method);
    }

    @Override
    public Object invoke(Object proxy, Method method, Object[] args) {
        String name = method.getName();
        if (method.getDeclaringClass() == Object.class) {
            switch (name) {
                case "equals":
                    return proxy == args[0];
                case "hashCode":
                    return System.identityHashCode(proxy);
                default:
                    return "FakeXmage session";
            }
        }
        calls.add(name);
        arguments.put(name, args == null ? new Object[0] : args);
        switch (name) {
            case "connectStart":
                if (acceptLogins) {
                    client.connected("alice@fake");
                    return true;
                }
                client.showMessage("Wrong password");
                return false;
            case "isConnected":
                return true;
            case "getUserName":
                return "alice";
            case "getLastError":
                return "";
            case "getMainRoomId":
                return MAIN_ROOM;
            case "exportTimeline":
                return "{\"savedGame\":1,\"seats\":[]}";
            case "getTable":
            case "getRoomChatId":
            case "getTableChatId":
            case "getGameChatId":
            case "getTournamentChatId":
                return Optional.empty();
            default:
                return defaultValue(method.getReturnType());
        }
    }

    private static Object defaultValue(Class<?> type) {
        if (type == boolean.class) {
            return false;
        }
        if (type == int.class) {
            return 0;
        }
        if (type == long.class) {
            return 0L;
        }
        return null;
    }
}
