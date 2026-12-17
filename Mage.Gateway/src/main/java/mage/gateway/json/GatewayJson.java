package mage.gateway.json;

import com.google.gson.ExclusionStrategy;
import com.google.gson.FieldAttributes;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.InstanceCreator;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.google.gson.JsonSerializer;
import com.google.gson.TypeAdapter;
import com.google.gson.TypeAdapterFactory;
import com.google.gson.reflect.TypeToken;
import com.google.gson.stream.JsonReader;
import com.google.gson.stream.JsonToken;
import com.google.gson.stream.JsonWriter;
import mage.game.match.MatchOptions;
import mage.game.tournament.TournamentOptions;
import mage.players.net.UserData;
import mage.view.CardsView;
import mage.view.ExileView;

import java.io.IOException;
import java.lang.reflect.ParameterizedType;
import java.lang.reflect.Type;
import java.util.Date;
import java.util.Optional;

/**
 * The gateway's JSON: XMage's view classes field by field (see mage.view), the way the server sends them to its client.
 * Every field is written, nulls included, so clients see stable keys. Dates are epoch milliseconds, Optional is its
 * value or null, UUIDs are strings and UUID-keyed maps are objects.
 * <p>
 * Requests decode into XMage's own option classes; fields a request leaves out keep XMage's defaults.
 *
 * @author Alex Alvarez
 */
public final class GatewayJson {

    private GatewayJson() {
    }

    public static Gson create() {
        return new GsonBuilder()
                .serializeNulls()
                .disableHtmlEscaping()
                .setExclusionStrategies(new RuntimeOnlyFields())
                .registerTypeAdapter(Date.class, new EpochMillisAdapter().nullSafe())
                .registerTypeAdapterFactory(new OptionalAdapterFactory())
                .registerTypeAdapter(UserData.class, (InstanceCreator<UserData>) type -> UserData.getDefaultUserDataView())
                .registerTypeAdapter(MatchOptions.class, (InstanceCreator<MatchOptions>) type -> new MatchOptions("", "", false))
                .registerTypeAdapter(TournamentOptions.class, (InstanceCreator<TournamentOptions>) type -> new TournamentOptions("", "", false))
                .registerTypeAdapter(ExileView.class, exileZone())
                .create();
    }

    /**
     * An exile zone is a map of its cards with a name and an id of its own (a card's "until this leaves" zone, named
     * after it): written as {id, name, cards}, since a map is otherwise written as its entries alone.
     */
    private static JsonSerializer<ExileView> exileZone() {
        return (zone, type, context) -> {
            JsonObject json = new JsonObject();
            json.add("id", context.serialize(zone.getId()));
            json.add("name", context.serialize(zone.getName()));
            json.add("cards", context.serialize(zone, CardsView.class));
            return json;
        };
    }

    /**
     * Fields that hold runtime machinery rather than data. Views have none today; this keeps a future one from
     * failing a whole event.
     */
    private static final class RuntimeOnlyFields implements ExclusionStrategy {

        @Override
        public boolean shouldSkipField(FieldAttributes field) {
            return shouldSkipClass(field.getDeclaredClass());
        }

        @Override
        public boolean shouldSkipClass(Class<?> type) {
            return Class.class.equals(type)
                    || Throwable.class.isAssignableFrom(type)
                    || Thread.class.isAssignableFrom(type)
                    || type.getName().startsWith("org.apache.log4j.");
        }
    }

    private static final class EpochMillisAdapter extends TypeAdapter<Date> {

        @Override
        public void write(JsonWriter out, Date value) throws IOException {
            out.value(value.getTime());
        }

        @Override
        public Date read(JsonReader in) throws IOException {
            return new Date(in.nextLong());
        }
    }

    private static final class OptionalAdapterFactory implements TypeAdapterFactory {

        @Override
        @SuppressWarnings("unchecked")
        public <T> TypeAdapter<T> create(Gson gson, TypeToken<T> typeToken) {
            if (!Optional.class.equals(typeToken.getRawType())) {
                return null;
            }
            Type type = typeToken.getType();
            Type valueType = type instanceof ParameterizedType
                    ? ((ParameterizedType) type).getActualTypeArguments()[0]
                    : Object.class;
            TypeAdapter<Object> valueAdapter = (TypeAdapter<Object>) gson.getAdapter(TypeToken.get(valueType));
            return (TypeAdapter<T>) new TypeAdapter<Optional<Object>>() {
                @Override
                public void write(JsonWriter out, Optional<Object> value) throws IOException {
                    if (value == null || !value.isPresent()) {
                        out.nullValue();
                    } else {
                        valueAdapter.write(out, value.get());
                    }
                }

                @Override
                public Optional<Object> read(JsonReader in) throws IOException {
                    if (in.peek() == JsonToken.NULL) {
                        in.nextNull();
                        return Optional.empty();
                    }
                    Object value = valueAdapter.read(in);
                    if (value == null) {
                        throw new JsonParseException("Optional value can't be decoded");
                    }
                    return Optional.of(value);
                }
            };
        }
    }
}
