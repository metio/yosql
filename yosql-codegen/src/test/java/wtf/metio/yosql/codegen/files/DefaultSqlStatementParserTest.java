/*
 * SPDX-FileCopyrightText: The yosql Authors
 * SPDX-License-Identifier: 0BSD
 */

package wtf.metio.yosql.codegen.files;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import wtf.metio.yosql.codegen.logging.LoggingObjectMother;
import wtf.metio.yosql.codegen.orchestration.ExecutionErrors;
import wtf.metio.yosql.codegen.orchestration.OrchestrationObjectMother;
import wtf.metio.yosql.internals.testing.configs.ConverterConfigurations;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import wtf.metio.yosql.models.immutables.FilesConfiguration;
import wtf.metio.yosql.models.immutables.SqlStatement;
import wtf.metio.yosql.internals.testing.configs.FilesConfigurations;
import wtf.metio.yosql.internals.testing.configs.RepositoriesConfigurations;

import java.nio.file.Paths;
import java.util.LinkedHashSet;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("DefaultSqlStatementParser")
class DefaultSqlStatementParserTest {

    /** What an editor writes at the head of a UTF-8 file when told to. */
    private static final String BYTE_ORDER_MARK = "\uFEFF";

    /**
     * The front matter every statement below needs: a parameter the generator cannot type fails the
     * build, and nothing here names a record to take a type from.
     */
    private static final String TYPED_PARAMETERS = """
            -- parameters:
            --   id: int
            --   name: string
            """;

    private static final String SQL = """
            INSERT INTO example_table (id, name, id)
            VALUES (:id, :name, :id);
            """;

    private DefaultSqlStatementParser parser;

    @BeforeEach
    void setUp() {
        parser = new DefaultSqlStatementParser(
                LoggingObjectMother.logger(),
                FilesObjectMother.sqlConfigurationFactory(
                        RepositoriesConfigurations.defaults(),
                        ConverterConfigurations.withConverters()),
                FilesConfigurations.defaults(),
                OrchestrationObjectMother.executionErrors());
    }

    @Nested
    @DisplayName("the separator between statements")
    class Separator {

        @TempDir
        Path directory;

        private List<SqlStatement> parse(final String content) throws IOException {
            final var file = directory.resolve("findTenant.sql");
            Files.writeString(file, content);
            return parser.parse(file).toList();
        }

        @Test
        @DisplayName("is not a separator inside a string literal")
        void shouldNotSplitInsideAStringLiteral() throws IOException {
            final var statements = parse("""
                    -- name: findTenant
                    -- returning: multiple
                    -- repository: com.example.persistence.TenantRepository
                    select split_part(name, ';', 1) from tenant
                    """);

            assertAll(
                    () -> assertEquals(1, statements.size(), () -> "cut into " + statements.size() + " statements"),
                    () -> assertEquals("select split_part(name, ';', 1) from tenant",
                            statements.getFirst().getRawStatement().strip()));
        }

        @Test
        @DisplayName("is not a separator inside a block comment")
        void shouldNotSplitInsideABlockComment() throws IOException {
            final var statements = parse("""
                    -- name: findTenant
                    -- returning: multiple
                    -- repository: com.example.persistence.TenantRepository
                    select id /* one; two */ from tenant
                    """);

            assertAll(
                    () -> assertEquals(1, statements.size(), () -> "cut into " + statements.size() + " statements"),
                    () -> assertEquals("select id /* one; two */ from tenant",
                            statements.getFirst().getRawStatement().strip()));
        }

        @Test
        @DisplayName("is the text it says it is, not a pattern")
        void shouldTreatTheSeparatorLiterally() throws IOException {
            final var statements = parse("""
                    --@yosql sqlStatementSeparator: |

                    -- name: findTenant
                    -- returning: multiple
                    -- repository: com.example.persistence.TenantRepository
                    select id from tenant|

                    -- name: findAccount
                    -- returning: multiple
                    -- repository: com.example.persistence.TenantRepository
                    select id from account|
                    """);

            assertAll(
                    () -> assertEquals(2, statements.size(),
                            () -> "as a pattern '|' matches everywhere and cuts every character apart, "
                                    + "giving " + statements.size() + " statements"),
                    () -> assertEquals("select id from tenant", statements.getFirst().getRawStatement().strip()),
                    () -> assertEquals("select id from account", statements.getLast().getRawStatement().strip()));
        }

        @Test
        @DisplayName("a byte order mark is not the first character of the front matter")
        void shouldDropAByteOrderMark() throws IOException {
            final var statements = parse(BYTE_ORDER_MARK + """
                    -- name: findTenant
                    -- returning: multiple
                    -- repository: com.example.persistence.TenantRepository
                    select id from tenant
                    """);

            assertAll(
                    () -> assertEquals(1, statements.size()),
                    () -> assertEquals("findTenant", statements.getFirst().getName(),
                            "with the mark in front, '-- name:' no longer opens a comment"),
                    () -> assertEquals("select id from tenant", statements.getFirst().getRawStatement().strip()));
        }

        @Test
        @DisplayName("the statement written under a pragma is still a statement")
        void shouldKeepTheStatementBelowAPragma() throws IOException {
            final var statements = parse("""
                    --@yosql sqlStatementSeparator: ;;

                    -- name: findTenant
                    -- returning: multiple
                    -- repository: com.example.persistence.TenantRepository
                    select id from tenant;;

                    -- name: findAccount
                    -- returning: multiple
                    -- repository: com.example.persistence.TenantRepository
                    select id from account;;
                    """);

            assertAll(
                    () -> assertEquals(2, statements.size(),
                            () -> "kept " + statements.stream().map(SqlStatement::getName).toList()),
                    () -> assertEquals("findTenant", statements.getFirst().getName()),
                    () -> assertEquals("select id from tenant", statements.getFirst().getRawStatement().strip()));
        }

        @Test
        @DisplayName("still separates the statements it stands between")
        void shouldStillSplitOrdinaryStatements() throws IOException {
            final var statements = parse("""
                    -- name: findTenant
                    -- returning: multiple
                    -- repository: com.example.persistence.TenantRepository
                    select id from tenant;

                    -- name: findAccount
                    -- returning: multiple
                    -- repository: com.example.persistence.TenantRepository
                    select id from account where label = 'a;b'
                    """);

            assertAll(
                    () -> assertEquals(2, statements.size()),
                    () -> assertEquals("findTenant", statements.getFirst().getName()),
                    () -> assertEquals("findAccount", statements.getLast().getName()),
                    () -> assertEquals("select id from account where label = 'a;b'",
                            statements.getLast().getRawStatement().strip()));
        }

    }

    @Nested
    @DisplayName("the licence header a file opens with")
    class Header {

        @TempDir
        Path directory;

        private List<SqlStatement> parse(final String content) throws IOException {
            final var file = directory.resolve("findTenant.sql");
            Files.writeString(file, content);
            return parser.parse(file).toList();
        }

        @Test
        @DisplayName("is dropped however many lines it runs to")
        void shouldDropABlockComment() throws IOException {
            final var statements = parse("""
                    /*
                     * SPDX-FileCopyrightText: The yosql Authors
                     * SPDX-License-Identifier: 0BSD
                     *
                     * A header nobody has to count the lines of.
                     */

                    -- name: findTenant
                    -- returning: multiple
                    -- repository: com.example.persistence.TenantRepository
                    select id from tenant
                    """);

            assertAll(
                    () -> assertEquals(1, statements.size()),
                    () -> assertEquals("findTenant", statements.getFirst().getName()),
                    () -> assertEquals("select id from tenant", statements.getFirst().getRawStatement().strip()));
        }

        @Test
        @DisplayName("is left alone where it is a vendor's hint rather than a header")
        void shouldKeepACommentInsideTheStatement() throws IOException {
            final var statements = parse("""
                    -- name: findTenant
                    -- returning: multiple
                    -- repository: com.example.persistence.TenantRepository
                    select /*+ INDEX(tenant tenant_pkey) */ id from tenant
                    """);

            assertTrue(statements.getFirst().getRawStatement().contains("/*+ INDEX(tenant tenant_pkey) */"),
                    statements.getFirst().getRawStatement());
        }

        @Test
        @DisplayName("is not dropped when the hint is what the statement opens with")
        void shouldKeepALeadingHint() throws IOException {
            // Checked on the header scan itself: a `--` line stops it, so a statement that opens with
            // a hint is one with no front matter at all, and that in turn takes its repository name
            // from where the file sits — which is more setup than the question needs.
            final var text = """
                    /*
                     * SPDX-FileCopyrightText: The yosql Authors
                     */

                    /*+ INDEX(tenant tenant_pkey) */ select id from tenant
                    """;

            assertTrue(DefaultSqlStatementParser.withoutHeader(text).contains("/*+ INDEX(tenant tenant_pkey) */"),
                    () -> "a hint is addressed to the database, not a licence to drop:\n"
                            + DefaultSqlStatementParser.withoutHeader(text));
        }

        @Test
        @DisplayName("is dropped when it really is a licence")
        void shouldStillDropALicence() {
            final var text = """
                    /*
                     * SPDX-FileCopyrightText: The yosql Authors
                     */

                    select id from tenant
                    """;

            assertEquals("select id from tenant", DefaultSqlStatementParser.withoutHeader(text).strip());
        }

        @Test
        @DisplayName("a comment inside the statement stays in the SQL rather than becoming configuration")
        void shouldKeepAMidStatementComment() throws IOException {
            final var statements = parse("""
                    -- name: findTenant
                    -- returning: multiple
                    -- repository: com.example.persistence.TenantRepository
                    select id
                    -- vendor: MySQL
                    from tenant
                    """);

            assertAll(
                    () -> assertEquals(1, statements.size()),
                    () -> assertTrue(statements.getFirst().getConfiguration().vendor().isEmpty(),
                            () -> "a remark below the SQL is not front matter, and reading it as such "
                                    + "silently set the vendor to "
                                    + statements.getFirst().getConfiguration().vendor().orElse("")),
                    () -> assertTrue(statements.getFirst().getRawStatement().contains("-- vendor: MySQL"),
                            () -> "and the line belongs to the statement:\n"
                                    + statements.getFirst().getRawStatement()));
        }

    }

    @Nested
    @DisplayName("the lines around and inside a statement")
    class Lines {

        private static final String FRONT_MATTER = """
                -- name: findTenant
                -- returning: multiple
                -- repository: com.example.persistence.TenantRepository
                """;

        private static final String UNNAMED_FRONT_MATTER = """
                -- returning: multiple
                -- repository: com.example.persistence.TenantRepository
                """;

        @TempDir
        Path directory;

        private ExecutionErrors errors;
        private DefaultSqlStatementParser parser;

        @BeforeEach
        void setUp() {
            errors = OrchestrationObjectMother.executionErrors();
            parser = parser(FilesConfigurations.defaults());
        }

        private DefaultSqlStatementParser parser(final FilesConfiguration files) {
            return new DefaultSqlStatementParser(
                    LoggingObjectMother.logger(),
                    FilesObjectMother.sqlConfigurationFactory(
                            RepositoriesConfigurations.defaults(),
                            ConverterConfigurations.withConverters(),
                            errors),
                    files,
                    errors);
        }

        private List<SqlStatement> parse(final String content) throws IOException {
            final var file = directory.resolve("findTenant.sql");
            Files.writeString(file, content);
            return parser.parse(file).toList();
        }

        @ParameterizedTest
        @ValueSource(strings = {
                "-- end of tenant queries",
                "-- vim: set ft=sql :",
                "/* end of tenant queries */",
                "-- first\n  -- second",
        })
        @DisplayName("a comment after the last separator is not a statement")
        void shouldIgnoreATrailingComment(final String comment) throws IOException {
            final var statements = parse(FRONT_MATTER + "select id from tenant;\n" + comment + "\n");

            assertAll(
                    () -> assertFalse(errors.hasErrors(), "the comment was read as front matter"),
                    () -> assertEquals(1, statements.size()),
                    () -> assertEquals("findTenant", statements.getFirst().getName()));
        }

        @Test
        @DisplayName("a comment between two statements does not take a number from them")
        void shouldNotNumberACommentBetweenStatements() throws IOException {
            final var statements = parse(UNNAMED_FRONT_MATTER + "select id from tenant;\n"
                    + "-- remark\n;\n"
                    + UNNAMED_FRONT_MATTER + "select name from tenant;\n");

            assertAll(
                    () -> assertFalse(errors.hasErrors(), "the comment was read as front matter"),
                    () -> assertEquals(List.of("findTenant", "findTenant2"),
                            statements.stream().map(SqlStatement::getName).toList()));
        }

        @Test
        @DisplayName("a blank line and a bare -- inside a string literal are part of the string")
        void shouldKeepBlankAndBareCommentLinesInALiteral() throws IOException {
            final var statements = parse(FRONT_MATTER + "select 'a\n\nb\n--\nc' from tenant\n");

            assertEquals("select 'a\n\nb\n--\nc' from tenant",
                    statements.getFirst().getRawStatement().strip());
        }

        @Test
        @DisplayName("a pragma inside a string literal is part of the string")
        void shouldKeepAPragmaLineInALiteral() throws IOException {
            final var statements = parse("--@yosql sqlStatementSeparator: ;;\n\n"
                    + FRONT_MATTER + "select 'a\n--@yosql x\nb' from tenant;;\n");

            assertAll(
                    () -> assertEquals(1, statements.size()),
                    () -> assertEquals("select 'a\n--@yosql x\nb' from tenant",
                            statements.getFirst().getRawStatement().strip()));
        }

        @Test
        @DisplayName("Windows line endings do not reach the SQL")
        void shouldNormaliseWindowsLineEndings() throws IOException {
            final var statements = parse(("--@yosql sqlStatementSeparator: ;;\n\n"
                    + FRONT_MATTER + "select id\nfrom tenant;;\n\n"
                    + FRONT_MATTER.replace("findTenant", "findAccount") + "select id\nfrom account;;\n")
                    .replace("\n", "\r\n"));

            assertAll(
                    () -> assertEquals(List.of("findTenant", "findAccount"),
                            statements.stream().map(SqlStatement::getName).toList()),
                    () -> assertEquals("select id\nfrom tenant\n", statements.getFirst().getRawStatement()),
                    () -> assertEquals("select id\nfrom account\n", statements.getLast().getRawStatement()));
        }

        @Test
        @DisplayName("a carriage return alone ends a line")
        void shouldReadCarriageReturnLineEndings() throws IOException {
            final var statements = parse((FRONT_MATTER + "select id\nfrom tenant;\n"
                    + FRONT_MATTER.replace("findTenant", "findAccount") + "select id\nfrom account;\n")
                    .replace('\n', '\r'));

            assertAll(
                    () -> assertEquals(List.of("findTenant", "findAccount"),
                            statements.stream().map(SqlStatement::getName).toList()),
                    () -> assertEquals("select id\nfrom tenant\n", statements.getFirst().getRawStatement()),
                    () -> assertEquals("select id\nfrom account\n", statements.getLast().getRawStatement()));
        }

        @Test
        @DisplayName("a separator that holds a line break matches Windows line endings")
        void shouldMatchAMultiLineSeparatorInAWindowsFile() throws IOException {
            parser = parser(FilesConfiguration.copyOf(FilesConfigurations.defaults())
                    .withSqlStatementSeparator("\n/\n"));

            final var statements = parse((FRONT_MATTER + "select id from tenant\n/\n"
                    + FRONT_MATTER.replace("findTenant", "findAccount") + "select id from account\n/\n")
                    .replace("\n", "\r\n"));

            assertAll(
                    () -> assertEquals(List.of("findTenant", "findAccount"),
                            statements.stream().map(SqlStatement::getName).toList()),
                    () -> assertEquals("select id from tenant\n", statements.getFirst().getRawStatement()));
        }

        @ParameterizedTest
        @ValueSource(strings = {"/* a /* b */", "/* todo"})
        @DisplayName("a block comment that is never closed does not hide the statement below it")
        void shouldKeepAStatementBelowAnOpenBlockComment(final String comment) throws IOException {
            final var statements = parse(FRONT_MATTER + comment + "\nselect 1;\n");

            assertAll(
                    () -> assertEquals(1, statements.size()),
                    () -> assertEquals("findTenant", statements.getFirst().getName()),
                    () -> assertTrue(statements.getFirst().getRawStatement().contains("select 1"),
                            statements.getFirst().getRawStatement()));
        }

    }

    @Test
    void extractParameterIndices() {
        final var indices = SqlStatementParser.extractParameterIndices("""
                INSERT INTO example_table (id, name)
                VALUES (:id, :name);
                """);

        assertAll(
                () -> assertIterableEquals(List.of(1), indices.get("id")),
                () -> assertIterableEquals(List.of(2), indices.get("name")));
    }

    @Test
    @DisplayName("a colon with no name after it is punctuation, not a parameter")
    void ignoreColonsThatNameNothing() {
        final var indices = SqlStatementParser.extractParameterIndices("""
                /*
                 * SPDX-FileCopyrightText: The yosql Authors
                 * SPDX-License-Identifier: 0BSD
                 */
                SELECT * FROM example_table WHERE id = :id;
                """);

        assertAll(
                () -> assertIterableEquals(List.of("id"), indices.keySet()),
                () -> assertIterableEquals(List.of(1), indices.get("id")));
    }

    @Test
    @DisplayName("a cast is not a parameter, and does not take an index from the ones that are")
    void ignorePostgresCasts() {
        final var indices = SqlStatementParser.extractParameterIndices("""
                SELECT payload::text
                FROM document
                WHERE tenant_id = :tenantId
                  AND id = :id;
                """);

        assertAll(
                () -> assertIterableEquals(List.of("tenantId", "id"), indices.keySet()),
                () -> assertIterableEquals(List.of(1), indices.get("tenantId")),
                () -> assertIterableEquals(List.of(2), indices.get("id")));
    }

    @Test
    @DisplayName("PgJDBC's escaped jsonb operator ?? is one literal question mark, not two parameters")
    void ignoreEscapedQuestionMarks() {
        final var indices = SqlStatementParser.extractParameterIndices(
                "select * from doc where data ?? 'k' and tags ??| array['a'] and id = :id");

        assertAll(
                () -> assertIterableEquals(List.of("id"), indices.keySet()),
                () -> assertIterableEquals(List.of(1), indices.get("id")));
    }

    @Test
    @DisplayName("an array slice is not a parameter")
    void ignoreArraySlices() {
        final var indices = SqlStatementParser.extractParameterIndices(
                "select tags[1:2], tags[lo:hi], tags[2:] from posts where id = :id");

        assertAll(
                () -> assertIterableEquals(List.of("id"), indices.keySet()),
                () -> assertIterableEquals(List.of(1), indices.get("id")));
    }

    @Test
    @DisplayName("a colon inside a string literal is part of the string")
    void ignoreColonsInsideStringLiterals() {
        final var indices = SqlStatementParser.extractParameterIndices("""
                SELECT to_char(created_at, 'YYYY-MM-DD HH24:MI:SS')
                FROM document
                WHERE id = :id;
                """);

        assertAll(
                () -> assertIterableEquals(List.of("id"), indices.keySet()),
                () -> assertIterableEquals(List.of(1), indices.get("id")));
    }

    @Test
    @DisplayName("a question mark inside a string literal is part of the string")
    void ignoreQuestionMarksInsideStringLiterals() {
        final var indices = SqlStatementParser.extractParameterIndices("""
                SELECT * FROM document WHERE title = 'why?' AND id = :id;
                """);

        assertAll(
                () -> assertIterableEquals(List.of("id"), indices.keySet()),
                () -> assertIterableEquals(List.of(1), indices.get("id")));
    }

    @Test
    @DisplayName("both spellings of a placeholder share one sequence of indices")
    void numberEverySpellingTogether() {
        final var indices = SqlStatementParser.extractParameterIndices("""
                SELECT * FROM example_table WHERE a = ? AND b = :b AND c = ?;
                """);

        assertAll(
                () -> assertIterableEquals(List.of(1, 3), indices.get(SqlStatementParser.UNNAMED_PARAMETERS)),
                () -> assertIterableEquals(List.of(2), indices.get("b")));
    }

    @Test
    void extractMultipleParameterIndices() {
        final var indices = SqlStatementParser.extractParameterIndices("""
                INSERT INTO example_table (id, name, name)
                VALUES (:id, :name, :name);
                """);

        assertAll(
                () -> assertIterableEquals(List.of(1), indices.get("id")),
                () -> assertIterableEquals(List.of(2, 3), indices.get("name")));
    }

    @Test
    void extractUnorderedParameterIndices() {
        final var indices = SqlStatementParser.extractParameterIndices("""
                INSERT INTO example_table (id, name, id)
                VALUES (:id, :name, :id);
                """);

        assertAll(
                () -> assertIterableEquals(List.of(1, 3), indices.get("id")),
                () -> assertIterableEquals(List.of(2), indices.get("name")));
    }

    @Test
    void extractParameterIndicesInOrder() {
        final var indices = SqlStatementParser.extractParameterIndices("""
                INSERT INTO example_table (id, name)
                VALUES (:id, :name);
                """);

        final var expectation = new LinkedHashSet<String>();
        expectation.add("id");
        expectation.add("name");
        assertIterableEquals(expectation, indices.keySet());
    }

    @Test
    void extractMultipleParameterIndicesInOrder() {
        final var indices = SqlStatementParser.extractParameterIndices("""
                INSERT INTO example_table (id, name, id)
                VALUES (:id, :name, :id);
                """);

        final var expectation = new LinkedHashSet<String>();
        expectation.add("id");
        expectation.add("name");
        assertIterableEquals(expectation, indices.keySet());
    }

    @Test
    void parseStatement() {
        final var source = Paths.get("writeData.sql");

        final var sqlStatement = parser.parseStatement(
                source, TYPED_PARAMETERS + SQL, 1);

        assertAll("statement attributes",
                () -> assertEquals(source, sqlStatement.getSourcePath(), "source"),
                () -> assertEquals(SQL, sqlStatement.getRawStatement(), "statement"),
                () -> assertNotNull(sqlStatement.getConfiguration(), "configuration")
        );
    }

    @Test
    void parseCallingStatement() {
        final var sqlStatement = parser.parseStatement(
                Paths.get("callData.sql"), TYPED_PARAMETERS + SQL, 1);

        assertAll("statement type",
                () -> assertTrue(sqlStatement.isCalling(), "calling"),
                () -> assertFalse(sqlStatement.isReading(), "reading"),
                () -> assertFalse(sqlStatement.isWriting(), "writing")
        );
    }

    @Test
    void parseReadingStatement() {
        final var sqlStatement = parser.parseStatement(
                Paths.get("readData.sql"), TYPED_PARAMETERS + SQL, 1);

        assertAll("statement type",
                () -> assertFalse(sqlStatement.isCalling(), "calling"),
                () -> assertTrue(sqlStatement.isReading(), "reading"),
                () -> assertFalse(sqlStatement.isWriting(), "writing")
        );
    }

    @Test
    void parseWritingStatement() {
        final var sqlStatement = parser.parseStatement(
                Paths.get("writeData.sql"), TYPED_PARAMETERS + SQL, 1);

        assertAll("statement type",
                () -> assertFalse(sqlStatement.isCalling(), "calling"),
                () -> assertFalse(sqlStatement.isReading(), "reading"),
                () -> assertTrue(sqlStatement.isWriting(), "writing")
        );
    }

    @Test
    void parseStatementNameFromFile() {
        final var sqlStatement = parser.parseStatement(
                Paths.get("writeData.sql"), TYPED_PARAMETERS + SQL, 1);

        assertEquals("writeData", sqlStatement.getName());
    }

    @Test
    void parseStatementNameFromFileWithMultipleStatementsInFile() {
        final var sqlStatement = parser.parseStatement(
                Paths.get("writeData.sql"), TYPED_PARAMETERS + SQL, 3);

        assertEquals("writeData3", sqlStatement.getName());
    }

    @Test
    void parseStatementNameFromFrontMatter() {
        final var statement = "-- name: someName\n" + TYPED_PARAMETERS + SQL;

        final var sqlStatement = parser.parseStatement(
                Paths.get("writeData.sql"), statement, 1);

        assertEquals("someName", sqlStatement.getName());
    }

    @Test
    void getStatementSplitter() {
        final var statement = """
                INSERT INTO example_table (id, name, id)
                VALUES (:id, :name, :id);;
                INSERT INTO example_table (id, name, id)
                VALUES (:id, :name, :id);;
                """;

        final var splitter = parser.getStatementSplitter("--@yosql sqlStatementSeparator: ;;");
        final var statements = splitter.split(statement);

        assertEquals(3, statements.length);
    }

}
