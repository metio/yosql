/*
 * SPDX-FileCopyrightText: The yosql Authors
 * SPDX-License-Identifier: 0BSD
 */

package wtf.metio.yosql.codegen.files;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import wtf.metio.yosql.codegen.exceptions.UnreadableFrontMatterException;
import wtf.metio.yosql.codegen.orchestration.OrchestrationObjectMother;
import wtf.metio.yosql.models.configuration.ReturningMode;
import wtf.metio.yosql.models.configuration.SqlStatementType;

import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("DefaultSqlConfigurationParser")
class DefaultSqlConfigurationParserTest {

    private static final Path SOURCE = Path.of("src", "main", "yosql", "tenant", "findTenant.sql");

    private DefaultSqlConfigurationParser parser;

    @BeforeEach
    void setUp() {
        parser = new DefaultSqlConfigurationParser(OrchestrationObjectMother.executionErrors());
    }

    @Test
    void shouldParseRepository() {
        final var yaml = """
                repository: com.example.MyRepository
                """;
        final var config = parser.parseConfig(SOURCE, yaml);
        assertTrue(config.repository().isPresent());
        assertEquals("com.example.MyRepository", config.repository().get());
    }

    @Test
    void shouldParseName() {
        final var yaml = """
                name: findItemByName
                """;
        final var config = parser.parseConfig(SOURCE, yaml);
        assertTrue(config.name().isPresent());
        assertEquals("findItemByName", config.name().get());
    }

    @Test
    void shouldParseDescription() {
        final var yaml = """
                description: some descriptive message about this statement
                """;
        final var config = parser.parseConfig(SOURCE, yaml);
        assertTrue(config.description().isPresent());
        assertEquals("some descriptive message about this statement", config.description().get());
    }

    @Test
    void shouldParseVendor() {
        final var yaml = """
                vendor: Postgres
                """;
        final var config = parser.parseConfig(SOURCE, yaml);
        assertTrue(config.vendor().isPresent());
        assertEquals("Postgres", config.vendor().get());
    }

    @Test
    void shouldParseTypeReading() {
        final var yaml = """
                type: READING
                """;
        final var config = parser.parseConfig(SOURCE, yaml);
        assertTrue(config.type().isPresent());
        assertEquals(SqlStatementType.READING, config.type().get());
    }

    @Test
    void shouldParseTypeWriting() {
        final var yaml = """
                type: WRITING
                """;
        final var config = parser.parseConfig(SOURCE, yaml);
        assertTrue(config.type().isPresent());
        assertEquals(SqlStatementType.WRITING, config.type().get());
    }

    @Test
    void shouldParseTypeCalling() {
        final var yaml = """
                type: CALLING
                """;
        final var config = parser.parseConfig(SOURCE, yaml);
        assertTrue(config.type().isPresent());
        assertEquals(SqlStatementType.CALLING, config.type().get());
    }

    @Test
    void shouldParseTypeReadingCaseInsensitive() {
        final var yaml = """
                type: reading
                """;
        final var config = parser.parseConfig(SOURCE, yaml);
        assertTrue(config.type().isPresent());
        assertEquals(SqlStatementType.READING, config.type().get());
    }

    @Test
    void shouldParseTypeWritingCaseInsensitive() {
        final var yaml = """
                type: writing
                """;
        final var config = parser.parseConfig(SOURCE, yaml);
        assertTrue(config.type().isPresent());
        assertEquals(SqlStatementType.WRITING, config.type().get());
    }

    @Test
    void shouldParseTypeCallingCaseInsensitive() {
        final var yaml = """
                type: calling
                """;
        final var config = parser.parseConfig(SOURCE, yaml);
        assertTrue(config.type().isPresent());
        assertEquals(SqlStatementType.CALLING, config.type().get());
    }

    @Test
    void shouldParseReturningModeNone() {
        final var yaml = """
                returning: NONE
                """;
        final var config = parser.parseConfig(SOURCE, yaml);
        assertTrue(config.returningMode().isPresent());
        assertEquals(ReturningMode.NONE, config.returningMode().get());
    }

    @Test
    void shouldParseReturningModeFirst() {
        final var yaml = """
                returning: SINGLE
                """;
        final var config = parser.parseConfig(SOURCE, yaml);
        assertTrue(config.returningMode().isPresent());
        assertEquals(ReturningMode.SINGLE, config.returningMode().get());
    }

    @Test
    void shouldParseReturningModeList() {
        final var yaml = """
                returning: MULTIPLE
                """;
        final var config = parser.parseConfig(SOURCE, yaml);
        assertTrue(config.returningMode().isPresent());
        assertEquals(ReturningMode.MULTIPLE, config.returningMode().get());
    }

    @Test
    void shouldParseReturningModeNoneCaseInsensitive() {
        final var yaml = """
                returning: none
                """;
        final var config = parser.parseConfig(SOURCE, yaml);
        assertTrue(config.returningMode().isPresent());
        assertEquals(ReturningMode.NONE, config.returningMode().get());
    }

    @Test
    void shouldParseReturningModeFirstCaseInsensitive() {
        final var yaml = """
                returning: single
                """;
        final var config = parser.parseConfig(SOURCE, yaml);
        assertTrue(config.returningMode().isPresent());
        assertEquals(ReturningMode.SINGLE, config.returningMode().get());
    }

    @Test
    void shouldParseReturningModeListCaseInsensitive() {
        final var yaml = """
                returning: multiple
                """;
        final var config = parser.parseConfig(SOURCE, yaml);
        assertTrue(config.returningMode().isPresent());
        assertEquals(ReturningMode.MULTIPLE, config.returningMode().get());
    }

    @Test
    void shouldParseExecuteOnceEnabled() {
        final var yaml = """
                executeOnce: true
                """;
        final var config = parser.parseConfig(SOURCE, yaml);
        assertTrue(config.executeOnce().isPresent());
        assertTrue(config.executeOnce().get());
    }

    @Test
    void shouldParseExecuteOnceDisabled() {
        final var yaml = """
                executeOnce: false
                """;
        final var config = parser.parseConfig(SOURCE, yaml);
        assertTrue(config.executeOnce().isPresent());
        assertFalse(config.executeOnce().get());
    }

    @Test
    void shouldParseExecuteBatchEnabled() {
        final var yaml = """
                executeBatch: true
                """;
        final var config = parser.parseConfig(SOURCE, yaml);
        assertTrue(config.executeBatch().isPresent());
        assertTrue(config.executeBatch().get());
    }

    @Test
    void shouldParseExecuteBatchDisabled() {
        final var yaml = """
                executeBatch: false
                """;
        final var config = parser.parseConfig(SOURCE, yaml);
        assertTrue(config.executeBatch().isPresent());
        assertFalse(config.executeBatch().get());
    }

    @Test
    void shouldParseCatchAndRethrowEnabled() {
        final var yaml = """
                catchAndRethrow: true
                """;
        final var config = parser.parseConfig(SOURCE, yaml);
        assertTrue(config.catchAndRethrow().isPresent());
        assertTrue(config.catchAndRethrow().get());
    }

    @Test
    void shouldParseCatchAndRethrowDisabled() {
        final var yaml = """
                catchAndRethrow: false
                """;
        final var config = parser.parseConfig(SOURCE, yaml);
        assertTrue(config.catchAndRethrow().isPresent());
        assertFalse(config.catchAndRethrow().get());
    }

    @Test
    void shouldParseThrowOnMultipleResultEnabled() {
        final var yaml = """
                throwOnMultipleResults: true
                """;
        final var config = parser.parseConfig(SOURCE, yaml);
        assertTrue(config.throwOnMultipleResults().isPresent());
        assertTrue(config.throwOnMultipleResults().get());
    }

    @Test
    void shouldParseThrowOnMultipleResultsDisabled() {
        final var yaml = """
                throwOnMultipleResults: false
                """;
        final var config = parser.parseConfig(SOURCE, yaml);
        assertTrue(config.throwOnMultipleResults().isPresent());
        assertFalse(config.throwOnMultipleResults().get());
    }

    @Test
    void shouldParseWritesReturnUpdateCountEnabled() {
        final var yaml = """
                writesReturnUpdateCount: true
                """;
        final var config = parser.parseConfig(SOURCE, yaml);
        assertTrue(config.writesReturnUpdateCount().isPresent());
        assertTrue(config.writesReturnUpdateCount().get());
    }

    @Test
    void shouldParseWritesReturnUpdateCountDisabled() {
        final var yaml = """
                writesReturnUpdateCount: false
                """;
        final var config = parser.parseConfig(SOURCE, yaml);
        assertTrue(config.writesReturnUpdateCount().isPresent());
        assertFalse(config.writesReturnUpdateCount().get());
    }

    @Test
    void shouldParseCreateConnectionEnabled() {
        final var yaml = """
                createConnection: true
                """;
        final var config = parser.parseConfig(SOURCE, yaml);
        assertTrue(config.createConnection().isPresent());
        assertTrue(config.createConnection().get());
    }

    @Test
    void shouldParseCreateConnectionDisabled() {
        final var yaml = """
                createConnection: false
                """;
        final var config = parser.parseConfig(SOURCE, yaml);
        assertTrue(config.createConnection().isPresent());
        assertFalse(config.createConnection().get());
    }

    @Test
    void shouldParseGenerateConnectionOverloadsEnabled() {
        final var yaml = """
                generateConnectionOverloads: true
                """;
        final var config = parser.parseConfig(SOURCE, yaml);
        assertTrue(config.generateConnectionOverloads().isPresent());
        assertTrue(config.generateConnectionOverloads().get());
    }

    @Test
    void shouldParseGenerateConnectionOverloadsDisabled() {
        final var yaml = """
                generateConnectionOverloads: false
                """;
        final var config = parser.parseConfig(SOURCE, yaml);
        assertTrue(config.generateConnectionOverloads().isPresent());
        assertFalse(config.generateConnectionOverloads().get());
    }

    @Test
    void shouldParseUsePreparedStatementEnabled() {
        final var yaml = """
                usePreparedStatement: true
                """;
        final var config = parser.parseConfig(SOURCE, yaml);
        assertTrue(config.usePreparedStatement().isPresent());
        assertTrue(config.usePreparedStatement().get());
    }

    @Test
    void shouldParseUsePreparedStatementDisabled() {
        final var yaml = """
                usePreparedStatement: false
                """;
        final var config = parser.parseConfig(SOURCE, yaml);
        assertTrue(config.usePreparedStatement().isPresent());
        assertFalse(config.usePreparedStatement().get());
    }





    @Test
    void shouldParseParameter() {
        final var yaml = """
                parameters:
                  - name: name
                    type: java.lang.String
                """;
        final var config = parser.parseConfig(SOURCE, yaml);
        assertEquals(1, config.parameters().size());
        assertAll(
                () -> assertEquals("name", config.parameters().get(0).name().get()),
                () -> assertEquals("java.lang.String", config.parameters().get(0).type().get()));
    }

    @Test
    void shouldParseParameters() {
        final var yaml = """
                parameters:
                  - name: string
                    type: java.lang.String
                  - name: bool
                    type: boolean
                  - name: number
                    type: int
                """;
        final var config = parser.parseConfig(SOURCE, yaml);
        assertEquals(3, config.parameters().size());
        assertAll(
                () -> assertEquals("string", config.parameters().get(0).name().get()),
                () -> assertEquals("java.lang.String", config.parameters().get(0).type().get()),
                () -> assertEquals("bool", config.parameters().get(1).name().get()),
                () -> assertEquals("boolean", config.parameters().get(1).type().get()),
                () -> assertEquals("number", config.parameters().get(2).name().get()),
                () -> assertEquals("int", config.parameters().get(2).type().get()));
    }

    @Test
    @DisplayName("a parameter that needs only a type can be written as one line")
    void shouldParseParameterShorthand() {
        final var yaml = """
                parameters:
                  name: java.lang.String
                """;
        final var config = parser.parseConfig(SOURCE, yaml);
        assertEquals(1, config.parameters().size());
        assertAll(
                () -> assertEquals("name", config.parameters().get(0).name().get()),
                () -> assertEquals("java.lang.String", config.parameters().get(0).type().get()));
    }

    @Test
    @DisplayName("the shorthand keeps the order the parameters were written in")
    void shouldParseParametersShorthand() {
        final var yaml = """
                parameters:
                  id: uuid
                  name: string
                  count: int
                """;
        final var config = parser.parseConfig(SOURCE, yaml);
        assertEquals(3, config.parameters().size());
        assertAll(
                () -> assertEquals("id", config.parameters().get(0).name().get()),
                () -> assertEquals("uuid", config.parameters().get(0).type().get()),
                () -> assertEquals("name", config.parameters().get(1).name().get()),
                () -> assertEquals("string", config.parameters().get(1).type().get()),
                () -> assertEquals("count", config.parameters().get(2).name().get()),
                () -> assertEquals("int", config.parameters().get(2).type().get()));
    }

    @Test
    @DisplayName("a shorthand entry with no type names a parameter whose type is inferred")
    void shouldParseParameterShorthandWithoutType() {
        final var yaml = """
                parameters:
                  id:
                """;
        final var config = parser.parseConfig(SOURCE, yaml);
        assertEquals(1, config.parameters().size());
        assertAll(
                () -> assertEquals("id", config.parameters().get(0).name().get()),
                () -> assertTrue(config.parameters().get(0).type().isEmpty()));
    }

    @Test
    @DisplayName("the list form still carries everything a parameter can say")
    void shouldParseParameterListFormAlongsideShorthand() {
        final var yaml = """
                parameters:
                  - name: name
                    type: java.lang.String
                    sqlType: 12
                """;
        final var config = parser.parseConfig(SOURCE, yaml);
        assertEquals(1, config.parameters().size());
        assertAll(
                () -> assertEquals("name", config.parameters().get(0).name().get()),
                () -> assertEquals("java.lang.String", config.parameters().get(0).type().get()),
                () -> assertEquals(12, config.parameters().get(0).sqlType().get()));
    }

    @Test
    @DisplayName("a converter is named by its class, and the rest is resolved later")
    void shouldParseResultRowConverter() {
        final var yaml = """
                resultRowConverter: com.example.MyConverter
                """;
        final var config = parser.parseConfig(SOURCE, yaml);
        assertTrue(config.resultRowConverter().isPresent());
        assertAll(
                () -> assertEquals("com.example.MyConverter", config.resultRowConverter().get().converterType().get()),
                () -> assertTrue(config.resultRowConverter().get().alias().isEmpty()),
                () -> assertTrue(config.resultRowConverter().get().methodName().isEmpty()),
                () -> assertTrue(config.resultRowConverter().get().resultType().isEmpty()));
    }

    @Test
    @DisplayName("a blank converter names nothing")
    void shouldIgnoreBlankResultRowConverter() {
        final var yaml = """
                resultRowConverter: "   "
                """;
        final var config = parser.parseConfig(SOURCE, yaml);
        assertTrue(config.resultRowConverter().isEmpty());
    }

    @Test
    @DisplayName("surrounding whitespace is not part of the class name")
    void shouldStripResultRowConverter() {
        final var yaml = """
                resultRowConverter: "  com.example.MyConverter  "
                """;
        final var config = parser.parseConfig(SOURCE, yaml);
        assertEquals("com.example.MyConverter", config.resultRowConverter().orElseThrow().converterType().orElseThrow());
    }

    @Test
    void shouldParseAnnotation() {
        final var yaml = """
                annotations:
                  - type: com.example.MyAnnotation
                    members:
                      - key: some
                        value: here
                        type: java.lang.String
                """;
        final var config = parser.parseConfig(SOURCE, yaml);
        assertFalse(config.annotations().isEmpty());
        assertAll("annotation",
                () -> assertEquals("com.example.MyAnnotation", config.annotations().get(0).type()),
                () -> assertAll("members",
                        () -> assertFalse(config.annotations().get(0).members().isEmpty()),
                        () -> assertEquals("some", config.annotations().get(0).members().get(0).key()),
                        () -> assertEquals("here", config.annotations().get(0).members().get(0).value()),
                        () -> assertEquals("java.lang.String", config.annotations().get(0).members().get(0).type())));
    }

    @Test
    void shouldParseAnnotations() {
        final var yaml = """
                annotations:
                  - type: com.example.MyAnnotation
                    members:
                      - key: some
                        value: here
                        type: java.lang.String
                  - type: com.example.OtherAnnotation
                    members:
                      - key: another
                        value: 12345
                        type: int
                """;
        final var config = parser.parseConfig(SOURCE, yaml);
        assertFalse(config.annotations().isEmpty());
        assertAll("annotation",
                () -> assertEquals("com.example.MyAnnotation", config.annotations().get(0).type()),
                () -> assertEquals("com.example.OtherAnnotation", config.annotations().get(1).type()),
                () -> assertAll("members",
                        () -> assertFalse(config.annotations().get(0).members().isEmpty()),
                        () -> assertEquals("some", config.annotations().get(0).members().get(0).key()),
                        () -> assertEquals("here", config.annotations().get(0).members().get(0).value()),
                        () -> assertEquals("java.lang.String", config.annotations().get(0).members().get(0).type()),
                        () -> assertEquals("another", config.annotations().get(1).members().get(0).key()),
                        () -> assertEquals("12345", config.annotations().get(1).members().get(0).value()),
                        () -> assertEquals("int", config.annotations().get(1).members().get(0).type())));
    }

    @Test
    void shouldParseAnnotationMembers() {
        final var yaml = """
                annotations:
                  - type: com.example.MyAnnotation
                    members:
                      - key: some
                        value: here
                        type: java.lang.String
                      - key: another
                        value: 12345
                        type: int
                """;
        final var config = parser.parseConfig(SOURCE, yaml);
        assertFalse(config.annotations().isEmpty());
        assertAll("annotation",
                () -> assertEquals("com.example.MyAnnotation", config.annotations().get(0).type()),
                () -> assertAll("members",
                        () -> assertFalse(config.annotations().get(0).members().isEmpty()),
                        () -> assertEquals("some", config.annotations().get(0).members().get(0).key()),
                        () -> assertEquals("here", config.annotations().get(0).members().get(0).value()),
                        () -> assertEquals("java.lang.String", config.annotations().get(0).members().get(0).type()),
                        () -> assertEquals("another", config.annotations().get(0).members().get(1).key()),
                        () -> assertEquals("12345", config.annotations().get(0).members().get(1).value()),
                        () -> assertEquals("int", config.annotations().get(0).members().get(1).type())));
    }

    @Test
    @DisplayName("front matter it cannot read is reported against the file it came from")
    void shouldNameTheFileOfUnreadableFrontMatter() {
        final var errors = OrchestrationObjectMother.executionErrors();
        // A description carried onto a second line: the continuation is where YAML expects the next
        // key, and its own account of that names a line of a fragment nobody can open.
        new DefaultSqlConfigurationParser(errors).parseConfig(SOURCE, """
                name: findTenant
                description: counts the tenants of an account, which is
                a sentence that carried on
                """);

        final var thrown = assertThrows(RuntimeException.class, () -> errors.runtimeException("failed"));
        final var reported = thrown.getSuppressed()[0];
        assertAll(
                () -> assertInstanceOf(UnreadableFrontMatterException.class, reported),
                () -> assertTrue(reported.getMessage().contains("findTenant.sql"), reported::getMessage),
                () -> assertNotNull(reported.getCause(), "the parser's own account is kept"));
    }

}
