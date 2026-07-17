package com.dragonsblade.utils;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.TextDecoration;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;

/**
 * Small helper for turning legacy '&amp;'-coded config strings into Adventure components.
 */
public final class MessageUtil {

    private static final LegacyComponentSerializer SERIALIZER = LegacyComponentSerializer.legacyAmpersand();

    private MessageUtil() {
    }

    /** Deserializes a legacy '&amp;'-coded string into a Component. Null-safe. */
    public static Component color(String input) {
        if (input == null || input.isEmpty()) {
            return Component.empty();
        }
        return SERIALIZER.deserialize(input);
    }

    /**
     * Same as {@link #color(String)} but with the default italics removed -
     * used for item names and lore, which Minecraft renders italic by default.
     */
    public static Component itemText(String input) {
        return color(input).decorationIfAbsent(TextDecoration.ITALIC, TextDecoration.State.FALSE);
    }

    /** Applies pairs of placeholder/value replacements to a raw string. */
    public static String replace(String message, String... replacements) {
        if (message == null) {
            return null;
        }
        for (int i = 0; i + 1 < replacements.length; i += 2) {
            message = message.replace(replacements[i], replacements[i + 1]);
        }
        return message;
    }
}
