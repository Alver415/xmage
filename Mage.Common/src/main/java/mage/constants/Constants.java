package mage.constants;

/**
 * @author BetaSteward_at_googlemail.com
 */
public final class Constants {

    private Constants() {
        throw new AssertionError();
    }

    public static final int FRAME_MAX_HEIGHT = 367;
    public static final int FRAME_MAX_WIDTH = 256;
    public static final int ART_MAX_HEIGHT = 168;
    public static final int ART_MAX_WIDTH = 227;
    public static final int SYMBOL_MAX_HEIGHT = 14;
    public static final int SYMBOL_MAX_WIDTH = 14;
    public static final int SYMBOL_MAX_XOFFSET = 27;
    public static final int SYMBOL_MAX_YOFFSET = 15;
    public static final int SYMBOL_MAX_SPACE = 14;
    public static final int CONTENT_MAX_XOFFSET = 15;
    public static final int ART_MAX_YOFFSET = 37;
    public static final int NAME_MAX_YOFFSET = 28;
    public static final int TYPE_MAX_YOFFSET = 223;
    public static final int ICON_MAX_HEIGHT = 16;
    public static final int ICON_MAX_WIDTH = 16;
    public static final int ICON_MAX_XOFFSET = 238;
    public static final int ICON_MAX_YOFFSET = 210;
    public static final int TEXT_MAX_YOFFSET = 232;
    public static final int TEXT_MAX_WIDTH = 227;
    public static final int TEXT_MAX_HEIGHT = 105;
    public static final int NAME_FONT_MAX_SIZE = 13;
    public static final int TEXT_FONT_MAX_SIZE = 11;
    public static final int POWBOX_MAX_TOP = 336;
    public static final int POWBOX_MAX_LEFT = 202;
    public static final int POWBOX_TEXT_MAX_TOP = 352;
    public static final int POWBOX_TEXT_MAX_LEFT = 212;
    public static final int DAMAGE_MAX_LEFT = 180;

    public static final double SCALE_FACTOR = 0.5;

    public static final int MIN_AVATAR_ID = 10;
    public static final int MAX_AVATAR_ID = 32;
    public static final int DEFAULT_AVATAR_ID = 10;

    public static final int MAX_CHAT_MESSAGE_SIZE = 500; // ignore too big messages

    /**
     * Time each player has during the game to play using his\her priority.
     */
    public static final int PRIORITY_TIME_SEC = 1200;

    public enum Option {
        ;
        public static final String POSSIBLE_ATTACKERS = "possibleAttackers";
        public static final String POSSIBLE_BLOCKERS = "possibleBlockers";
        public static final String SPECIAL_BUTTON = "specialButton";
        // used to control automatic answers of optional effects
        public static final String ORIGINAL_ID = "originalId";
        public static final String SECOND_MESSAGE = "secondMessage";
        public static final String HINT_TEXT = "hintText";
        public static final String AUTO_ANSWER_MESSAGE = "autoAnswerMessage";
        // the object a question is about (the source of the ability asking), so a client can show the question on it
        public static final String SOURCE_ID = "sourceId";
        // how many objects a choice of targets or cards takes, so a client can collect them all before sending any
        public static final String MIN_TARGETS = "minTargets";
        public static final String MAX_TARGETS = "maxTargets";
        // whether a choice of targets is a targeting choice (rule 115)
        public static final String TARGETING = "targeting";
        // the stack object whose ability asks the choice (its targets, or a choice made as it resolves); absent if none
        public static final String SOURCE_STACK_ID = "sourceStackId";
        // what a choice of targets or cards is for (a TargetPurpose name); absent for a general one
        public static final String TARGET_PURPOSE = "targetPurpose";
        // set on the mulligan question, so a client can tell it from other yes/no questions
        public static final String MULLIGAN = "mulligan";
    }
}
