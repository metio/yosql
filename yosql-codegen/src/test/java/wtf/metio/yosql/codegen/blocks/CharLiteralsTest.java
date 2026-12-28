/*
 * SPDX-FileCopyrightText: The yosql Authors
 * SPDX-License-Identifier: 0BSD
 */

package wtf.metio.yosql.codegen.blocks;

import com.palantir.javapoet.CodeBlock;
import com.palantir.javapoet.FieldSpec;
import com.palantir.javapoet.JavaFile;
import com.palantir.javapoet.TypeSpec;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;
import wtf.metio.yosql.codegen.dao.JavaCompilation;

import javax.lang.model.element.Modifier;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Stream;

@DisplayName("CharLiterals")
class CharLiteralsTest {

    /**
     * Every escape that is accepted, with the character javac reads from it.
     */
    private static final Map<String, Character> ESCAPES = Map.ofEntries(
            Map.entry("\\b", '\b'),
            Map.entry("\\t", '\t'),
            Map.entry("\\n", '\n'),
            Map.entry("\\f", '\f'),
            Map.entry("\\r", '\r'),
            Map.entry("\\s", ' '),
            Map.entry("\\\"", '"'),
            Map.entry("\\'", '\''),
            Map.entry("\\\\", '\\'),
            Map.entry("\\0", (char) 0),
            Map.entry("\\77", (char) 63),
            Map.entry("\\377", (char) 255),
            Map.entry("\\uu0041", 'A'),
            Map.entry("\\u00e9", (char) 0xe9),
            Map.entry("\\u0027", '\''),
            Map.entry("\\u005c", '\\'),
            Map.entry("\\u005C", '\\'),
            Map.entry("\\u000a", '\n'),
            Map.entry("\\u000D", '\r'),
            Map.entry("\\u2028", (char) 0x2028),
            Map.entry("\\u2029", (char) 0x2029));

    static Stream<Arguments> literals() {
        return Stream.of(
                Arguments.of("a", "'a'"),
                Arguments.of(" ", "' '"),
                Arguments.of("$", "'$'"),
                Arguments.of("\"", "'\"'"),
                Arguments.of("'", "'\\''"),
                Arguments.of("\\", "'\\\\'"),
                Arguments.of("\b", "'\\b'"),
                Arguments.of("\t", "'\\t'"),
                Arguments.of("\n", "'\\n'"),
                Arguments.of("\f", "'\\f'"),
                Arguments.of("\r", "'\\r'"),
                Arguments.of(String.valueOf((char) 1), "'\\u0001'"),
                Arguments.of(String.valueOf((char) 0xd800), "'\\ud800'"),
                Arguments.of(String.valueOf((char) 0x2028), "'\\u2028'"),
                Arguments.of(String.valueOf((char) 0x2029), "'\\u2029'"),
                Arguments.of("\\n", "'\\n'"),
                Arguments.of("\\s", "'\\s'"),
                Arguments.of("\\0", "'\\0'"),
                Arguments.of("\\77", "'\\77'"),
                Arguments.of("\\377", "'\\377'"),
                Arguments.of("\\uu0041", "'\\uu0041'"),
                Arguments.of("\\u00e9", "'\\u00e9'"),
                Arguments.of("\\u2028", "'\\u2028'"),
                Arguments.of("\\u0027", "'\\''"),
                Arguments.of("\\u005c", "'\\\\'"),
                Arguments.of("\\u005C", "'\\\\'"),
                Arguments.of("\\u000a", "'\\n'"),
                Arguments.of("\\u000D", "'\\r'"));
    }

    @ParameterizedTest
    @MethodSource("literals")
    @DisplayName("writes one character or one escape sequence as a literal")
    void shouldWriteLiteral(final String value, final String expected) {
        Assertions.assertEquals(Optional.of(expected), CharLiterals.literal(value));
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "ab", "\\x", "\\400", "\\u12", "\uD83D\uDE00", "\\u005c\\u005c"})
    @DisplayName("rejects everything that is no single char")
    void shouldRejectOtherValues(final String value) {
        Assertions.assertEquals(Optional.empty(), CharLiterals.literal(value));
    }

    @Test
    @DisplayName("writes literals that javac reads back as the configured character")
    void shouldSurviveCompilation() throws ReflectiveOperationException {
        // given
        final var expected = new LinkedHashMap<String, Character>(ESCAPES);
        for (char character = 0; character <= 0xff; character++) {
            expected.put(String.valueOf(character), character);
        }
        for (final var character : new int[]{
                0x2028, 0x2029, 0xd800, 0xdbff, 0xdc00, 0xdfff, 0xfeff, 0xfffe, 0xffff}) {
            expected.put(String.valueOf((char) character), (char) character);
        }
        final var literals = expected.keySet().stream()
                .map(value -> CodeBlock.of("$L", CharLiterals.literal(value).orElseThrow()))
                .collect(CodeBlock.joining(",\n", "{\n", "\n}"));
        final var type = TypeSpec.classBuilder("Chars")
                .addModifiers(Modifier.PUBLIC, Modifier.FINAL)
                .addField(FieldSpec.builder(char[].class, "VALUES", Modifier.PUBLIC, Modifier.STATIC, Modifier.FINAL)
                        .initializer(literals)
                        .build())
                .build();
        final var source = JavaFile.builder("com.example", type).build().toString();

        // when
        final var values = (char[]) load(source).getField("VALUES").get(null);

        // then
        final var characters = List.copyOf(expected.values());
        Assertions.assertEquals(characters.size(), values.length);
        for (int index = 0; index < values.length; index++) {
            Assertions.assertEquals((int) characters.get(index), (int) values[index], "literal " + index);
        }
    }

    private static Class<?> load(final String source) throws ClassNotFoundException {
        try {
            return JavaCompilation.compileAndLoad(List.of(new JavaCompilation.Source("com.example.Chars", source)))
                    .loadClass("com.example.Chars");
        } catch (final IllegalStateException exception) {
            return Assertions.fail(exception.getMessage() + "\n" + source, exception);
        }
    }

}
