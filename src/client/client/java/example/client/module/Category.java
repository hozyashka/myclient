package example.client.module;

/** Разделы меню. */
public enum Category {
    COMBAT("Combat"),
    MOVEMENT("Movement"),
    VISUAL("Visual"),
    PLAYER("Player"),
    CLIENT("Client");

    public final String label;

    Category(String label) { this.label = label; }
}
