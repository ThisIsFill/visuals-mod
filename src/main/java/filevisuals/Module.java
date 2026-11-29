package filevisuals;

public enum Module {
    TAPE_MOUSE("Tape Mouse", 0),
    NO_FRIEND_DAMAGE("No Friend Damage", 0),
    AUTO_SPRINT("Auto Sprint", 1),
    PVP_SAVE("PvP Save", 1),
    FULL_BRIGHT("FullBright", 2),
    ZOOM("Zoom", 2),
    HUD("HUD", 2),
    CROSSHAIR("Crosshair", 2),
    TARGET_HUD("Target HUD", 2),
    STREAMER("Streamer Mode", 2),
    BOOST_FPS("Boost FPS", 2);

    public final String title;
    public final int tab;

    Module(String title, int tab) {
        this.title = title;
        this.tab = tab;
    }

    public boolean enabled() {
        return Config.get().enabled.getOrDefault(name(), this == ZOOM || this == HUD);
    }

    public void toggle() {
        boolean on = !enabled();
        if (this == BOOST_FPS) {
            if (on) Boost.apply(); else Boost.restore();
        }
        Config.get().enabled.put(name(), on);
        Config.save();
        Hud.notify((on ? "Вы включили функцию " : "Вы выключили функцию ") + title + ".");
    }

    public int key() {
        return Config.get().keys.getOrDefault(name(), this == ZOOM ? 67 /* C */ : -1);
    }

    public void setKey(int key) {
        Config.get().keys.put(name(), key);
        Config.save();
    }
}
