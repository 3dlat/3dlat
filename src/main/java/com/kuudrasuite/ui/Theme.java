package com.kuudrasuite.ui;

/** Colour pairs of the interface: the main colour, and the one its gradients run into. */
public enum Theme {
    LAVA(0xFF8A2B, 0xFFE0352B),
    GOLD(0xFFD24A, 0xFFE8872B),
    POISON(0x6BE675, 0xFF1FA66A),
    ICE(0x5CC8FF, 0xFF3A6BF0),
    VOID(0xC58BFF, 0xFF7A3DF0);

    private final int main;
    private final int deep;

    Theme(final int main, final int deep) {
        this.main = 0xFF000000 | main;
        this.deep = 0xFF000000 | deep;
    }

    public int main() {
        return main;
    }

    public int deep() {
        return deep;
    }
}
