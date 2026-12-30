package dev.killfx;

/** Чтобы добавить сцену: новая константа здесь, ветка в WorldFx и строка в tools/generate_assets.py. */
public enum Scene {
    KING("king", "КОРОЛЬ", 0xFFC93C, 0x1A0F2E, 0xC98A1B),
    REAPER("reaper", "ЖНЕЦ", 0x9B5CFF, 0x05030A, 0x2A1540),
    TITAN("titan", "ТИТАН", 0xFF5A1F, 0x14020A, 0xA32408),
    SINGULARITY("singularity", "СИНГУЛЯРНОСТЬ", 0x5CE1FF, 0x000006, 0x14123A),
    SERAPH("seraph", "СЕРАФИМ", 0xFFF3B0, 0x3A6FD8, 0xE8F4FF);

    public final String id;
    public final String title;
    public final int accent, skyTop, skyHorizon;

    Scene(String id, String title, int accent, int skyTop, int skyHorizon) {
        this.id = id;
        this.title = title;
        this.accent = accent;
        this.skyTop = skyTop;
        this.skyHorizon = skyHorizon;
    }
}
