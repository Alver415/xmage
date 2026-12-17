package mage.gateway.json;

import com.google.gson.Gson;
import com.google.gson.JsonObject;
import mage.constants.SkillLevel;
import mage.game.ExileZone;
import mage.game.match.MatchOptions;
import mage.players.PlayerType;
import mage.players.net.UserData;
import mage.view.ExileView;
import org.junit.jupiter.api.Test;

import java.util.Date;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * @author Alex Alvarez
 */
public class GatewayJsonTest {

    private final Gson gson = GatewayJson.create();

    @SuppressWarnings("unused")
    private static final class Sample {
        String present = "x";
        String absent = null;
        Date when = new Date(1234L);
        Optional<UUID> chat = Optional.of(new UUID(0, 1));
        Optional<String> none = Optional.empty();
        PlayerType type = PlayerType.COMPUTER_MAD;
        Map<UUID, Integer> counts = new LinkedHashMap<>();
        Class<?> machinery = String.class;
        RuntimeException failure = new RuntimeException("no");
    }

    @Test
    public void writesViewsFieldByFieldWithStableKeys() {
        Sample sample = new Sample();
        sample.counts.put(new UUID(0, 2), 3);
        JsonObject json = gson.toJsonTree(sample).getAsJsonObject();

        assertThat(json.get("present").getAsString()).isEqualTo("x");
        assertThat(json.has("absent")).isTrue();
        assertThat(json.get("absent").isJsonNull()).isTrue();
        assertThat(json.get("when").getAsLong()).isEqualTo(1234L);
        assertThat(json.get("chat").getAsString()).isEqualTo(new UUID(0, 1).toString());
        assertThat(json.get("none").isJsonNull()).isTrue();
        assertThat(json.get("type").getAsString()).isEqualTo("COMPUTER_MAD");
        assertThat(json.getAsJsonObject("counts").get(new UUID(0, 2).toString()).getAsInt()).isEqualTo(3);
        assertThat(json.has("machinery")).isFalse();
        assertThat(json.has("failure")).isFalse();
        assertThat(gson.toJson("<b>&</b>")).isEqualTo("\"<b>&</b>\"");
    }

    @Test
    public void writesAnExileZoneWithItsNameAndId() {
        UUID id = new UUID(0, 7);
        JsonObject json = gson.toJsonTree(new ExileView(new ExileZone(id, "Lagrella, the Magpie - Exile"), null, null))
                .getAsJsonObject();

        assertThat(json.get("id").getAsString()).isEqualTo(id.toString());
        assertThat(json.get("name").getAsString()).isEqualTo("Lagrella, the Magpie - Exile");
        assertThat(json.get("cards").isJsonObject()).isTrue();
    }

    @Test
    public void decodesXmageOptionsOverTheirDefaults() {
        MatchOptions options = gson.fromJson("{\"name\":\"Duel\",\"gameType\":\"Two Player Duel\",\"deckType\":\"Constructed - Vintage\","
                + "\"winsNeeded\":2,\"playerTypes\":[\"HUMAN\",\"COMPUTER_MAD\"]}", MatchOptions.class);
        assertThat(options.getName()).isEqualTo("Duel");
        assertThat(options.getWinsNeeded()).isEqualTo(2);
        assertThat(options.getPlayerTypes()).containsExactly(PlayerType.HUMAN, PlayerType.COMPUTER_MAD);
        // left out: XMage's defaults
        assertThat(options.getSkillLevel()).isEqualTo(SkillLevel.CASUAL);
        assertThat(options.getBannedUsers()).isEmpty();

        UserData defaults = UserData.getDefaultUserDataView();
        UserData data = gson.fromJson("{\"avatarId\":5}", UserData.class);
        assertThat(data.getAvatarId()).isEqualTo(5);
        assertThat(data.isManaPoolAutomatic()).isEqualTo(defaults.isManaPoolAutomatic());
        assertThat(data.getUserSkipPrioritySteps()).isNotNull();
    }
}
