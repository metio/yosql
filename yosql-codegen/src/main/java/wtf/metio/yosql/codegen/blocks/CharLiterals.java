/*
 * SPDX-FileCopyrightText: The yosql Authors
 * SPDX-License-Identifier: 0BSD
 */
package wtf.metio.yosql.codegen.blocks;

import java.util.Optional;
import java.util.regex.Pattern;

/**
 * Turns a configured value into a Java char literal.
 */
final class CharLiterals {

    private static final Pattern UNICODE_ESCAPE = Pattern.compile("\\\\u+([0-9a-fA-F]{4})");
    private static final Pattern ESCAPE_SEQUENCE =
            Pattern.compile("\\\\([btnfrs\"'\\\\]|[0-7][0-7]?|[0-3][0-7][0-7])");

    private CharLiterals() {
        // utility class
    }

    /**
     * Accepts a single character, which is escaped where Java requires it, or a single Java escape
     * sequence, which is kept as written.
     *
     * @param value the configured value
     * @return the Java char literal, quotes included, or empty when the value is no single char
     */
    static Optional<String> literal(final String value) {
        if (value.length() == 1) {
            return Optional.of(quote(escape(value.charAt(0))));
        }
        final var unicode = UNICODE_ESCAPE.matcher(value);
        if (unicode.matches()) {
            final var character = (char) Integer.parseInt(unicode.group(1), 16);
            return Optional.of(quote(endsLiteral(character) ? escape(character) : value));
        }
        if (ESCAPE_SEQUENCE.matcher(value).matches()) {
            return Optional.of(quote(value));
        }
        return Optional.empty();
    }

    /**
     * javac translates unicode escapes before it reads the literal, so these characters break it
     * even when they are written as one.
     */
    private static boolean endsLiteral(final char character) {
        return character == '\'' || character == '\\' || character == '\n' || character == '\r';
    }

    private static String quote(final String content) {
        return "'" + content + "'";
    }

    private static String escape(final char character) {
        return switch (character) {
            case '\b' -> "\\b";
            case '\t' -> "\\t";
            case '\n' -> "\\n";
            case '\f' -> "\\f";
            case '\r' -> "\\r";
            case '\'' -> "\\'";
            case '\\' -> "\\\\";
            default -> needsUnicodeEscape(character)
                    ? String.format("\\u%04x", (int) character)
                    : String.valueOf(character);
        };
    }

    /**
     * A lone surrogate has no encoding, so writing it raw would replace it in the file. JavaPoet
     * splits the code it emits at the line and the paragraph separator, which would break the
     * literal across two lines.
     */
    private static boolean needsUnicodeEscape(final char character) {
        return Character.isISOControl(character)
                || Character.isSurrogate(character)
                || character == 0x2028
                || character == 0x2029;
    }

}
