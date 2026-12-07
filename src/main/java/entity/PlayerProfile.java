package entity;

import java.util.Objects;

/** The identity and chip balance retained between poker sessions on this computer. */
public final class PlayerProfile {
    private final String id;
    private final String name;
    private final String photo;
    private final int chips;
    private final Appearance appearance;

    public PlayerProfile(String id, String name, String photo, int chips) {
        this(id, name, photo, chips, Appearance.DEFAULT);
    }

    public PlayerProfile(String id, String name, String photo, int chips, Appearance appearance) {
        if (id == null || id.isBlank() || name == null || name.isBlank()) {
            throw new IllegalArgumentException("A player profile needs an ID and a name.");
        }
        if (chips < 0) {
            throw new IllegalArgumentException("Chip balance cannot be negative.");
        }
        this.id = id;
        this.name = name;
        this.photo = Objects.requireNonNull(photo, "photo");
        this.chips = chips;
        this.appearance = Objects.requireNonNull(appearance);
    }

    public String getId() {
        return id;
    }

    public String getName() {
        return name;
    }

    /** Local image path or bundled resource name. */
    public String getPhoto() {
        return photo;
    }

    public int getChips() {
        return chips;
    }

    public Appearance getAppearance() {
        return appearance;
    }
}
