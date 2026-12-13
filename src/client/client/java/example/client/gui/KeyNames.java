package example.client.gui;

/** Названия клавиш для кодов SDL (так в 26.3 приходят коды клавиатуры). */
public final class KeyNames {
    private KeyNames() {}

    public static String of(int sc) {
        if (sc < 0) return "NONE";
        if (sc >= 4 && sc <= 29) return String.valueOf((char) ('A' + (sc - 4)));
        if (sc >= 30 && sc <= 38) return String.valueOf((char) ('1' + (sc - 30)));
        if (sc == 39) return "0";
        if (sc >= 58 && sc <= 69) return "F" + (sc - 57);
        if (sc >= 89 && sc <= 97) return "NUM" + (sc - 88);
        return switch (sc) {
            case 40 -> "ENTER";
            case 41 -> "ESC";
            case 42 -> "BACKSPACE";
            case 43 -> "TAB";
            case 44 -> "SPACE";
            case 45 -> "-";
            case 46 -> "=";
            case 47 -> "[";
            case 48 -> "]";
            case 49 -> "\\";
            case 51 -> ";";
            case 52 -> "'";
            case 53 -> "`";
            case 54 -> ",";
            case 55 -> ".";
            case 56 -> "/";
            case 57 -> "CAPS";
            case 73 -> "INSERT";
            case 74 -> "HOME";
            case 75 -> "PGUP";
            case 76 -> "DEL";
            case 77 -> "END";
            case 78 -> "PGDN";
            case 79 -> "RIGHT";
            case 80 -> "LEFT";
            case 81 -> "DOWN";
            case 82 -> "UP";
            case 98 -> "NUM0";
            case 224 -> "L-CTRL";
            case 225 -> "L-SHIFT";
            case 226 -> "L-ALT";
            case 228 -> "R-CTRL";
            case 229 -> "R-SHIFT";
            case 230 -> "R-ALT";
            default -> "KEY " + sc;
        };
    }
}
