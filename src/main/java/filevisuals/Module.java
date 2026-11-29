package filevisuals;

public enum Module {
    TAPE_MOUSE("Tape Mouse", 0),
    AUTO_SPRINT("Auto Sprint", 1),
    FULL_BRIGHT("FullBright", 2),
    ZOOM("Zoom", 2),
    HUD("HUD", 2);

    public final String title;
    public final int tab;

    Module(String title, int tab) {
        this.title = title;
        this.tab = tab;
    }

    public boolean enabled() {
        Config c = Config.get();
        return switch (this) {
            case TAPE_MOUSE -> c.tapeMouse;
            case AUTO_SPRINT -> c.autoSprint;
            case FULL_BRIGHT -> c.fullBright;
            case ZOOM -> c.zoom;
            case HUD -> c.hud;
        };
    }

    public void toggle() {
        Config c = Config.get();
        switch (this) {
            case TAPE_MOUSE -> c.tapeMouse = !c.tapeMouse;
            case AUTO_SPRINT -> c.autoSprint = !c.autoSprint;
            case FULL_BRIGHT -> c.fullBright = !c.fullBright;
            case ZOOM -> c.zoom = !c.zoom;
            case HUD -> c.hud = !c.hud;
        }
        Config.save();
        Hud.notify((enabled() ? "Вы включили функцию " : "Вы выключили функцию ") + title + ".");
    }

    public int key() {
        Config c = Config.get();
        return switch (this) {
            case TAPE_MOUSE -> c.tapeMouseKey;
            case AUTO_SPRINT -> c.autoSprintKey;
            case FULL_BRIGHT -> c.fullBrightKey;
            case ZOOM -> c.zoomKey;
            case HUD -> c.hudKey;
        };
    }

    public void setKey(int key) {
        Config c = Config.get();
        switch (this) {
            case TAPE_MOUSE -> c.tapeMouseKey = key;
            case AUTO_SPRINT -> c.autoSprintKey = key;
            case FULL_BRIGHT -> c.fullBrightKey = key;
            case ZOOM -> c.zoomKey = key;
            case HUD -> c.hudKey = key;
        }
        Config.save();
    }
}
