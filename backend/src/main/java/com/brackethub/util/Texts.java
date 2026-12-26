package com.brackethub.util;

public final class Texts {

    private Texts() {
    }

    public static String strip(String value) {
        return value == null ? null : value.strip();
    }
}