package dev.padviewer.render;

/** All designs, by id. */
public final class Skins {
    public static final String[] IDS = {"ps4", "ps5", "xbox", "vader"};

    private Skins() {
    }

    public static Skin create(String id) {
        if (id == null) id = "ps5";
        switch (id) {
            case "ps4": return new Ps4Skin();
            case "xbox": return new XboxSkin();
            case "vader": return new VaderSkin();
            default: return new Ps5Skin();
        }
    }
}
