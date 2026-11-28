package pl.bskrzynia;

import java.util.Locale;

public enum AnimationType {
    BEAM, BLACKHOLE, CLOCKWORK, DRAGON, EXPLOSION, FIREWORKS, GALAXY, HELIX, LIGHTNING, METEOR, PORTAL, SHUFFLE;

    public static AnimationType fromString(String s) {
        if (s == null) return null;
        try {
            return valueOf(s.toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            return null;
        }
    }
}
