/*
 * SPDX-FileCopyrightText: The yosql Authors
 * SPDX-License-Identifier: 0BSD
 */
package wtf.metio.yosql.codegen.files;

import org.slf4j.cal10n.LocLogger;
import wtf.metio.yosql.codegen.exceptions.UnusableStatementSeparatorException;
import wtf.metio.yosql.codegen.lifecycle.ApplicationErrors;
import wtf.metio.yosql.codegen.lifecycle.ParseLifecycle;
import wtf.metio.yosql.codegen.orchestration.ExecutionErrors;
import wtf.metio.yosql.models.immutables.FilesConfiguration;
import wtf.metio.yosql.models.immutables.SqlStatement;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.StringReader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Consumer;
import java.util.regex.Pattern;
import java.util.stream.Stream;

/**
 * Default SQL statement parser.
 */
public final class DefaultSqlStatementParser implements SqlStatementParser {

    private static final String SQL_COMMENT_PREFIX = "--";
    private static final String BLOCK_COMMENT_START = "/*";
    private static final String OPTIMIZER_HINT_START = "/*+";
    private static final String BLOCK_COMMENT_END = "*/";
    private static final String NEWLINE = "\n";
    private static final Pattern LINE_ENDING = Pattern.compile("\\r\\n?");
    private static final String SENTINEL = "x";
    private static final char BYTE_ORDER_MARK = '\uFEFF';
    private static final String YOSQL_PRAGMA = SQL_COMMENT_PREFIX + "@yosql";
    private static final Pattern CUSTOM_SQL_STATEMENT_SEPARATOR = Pattern.compile(
            YOSQL_PRAGMA + " sqlStatementSeparator: ([^\\n]*)");

    private final Pattern defaultStatementSplitter;
    private final LocLogger logger;
    private final SqlConfigurationFactory factory;
    private final FilesConfiguration files;
    private final ExecutionErrors errors;

    public DefaultSqlStatementParser(
            final LocLogger logger,
            final SqlConfigurationFactory factory,
            final FilesConfiguration files,
            final ExecutionErrors errors) {
        defaultStatementSplitter = splitter(files.sqlStatementSeparator(), "files.sqlStatementSeparator");
        this.logger = logger;
        this.factory = factory;
        this.files = files;
        this.errors = errors;
    }

    @Override
    public Stream<SqlStatement> parse(final Path source) {
        try {
            final var charset = files.sqlFilesCharset();
            final var rawText = withLineFeeds(withoutByteOrderMark(Files.readString(source, charset)));
            final var skippedText = withoutHeader(rawText);
            final var splitter = getStatementSplitter(rawText);
            // Sequential, and deliberately so. The index counts a statement's position in its file,
            // and a method's name is built from it when several share a name — so which statement
            // gets which number decides what the generated method is called. In parallel the
            // scheduler decides that, and the same file produces `getX2` for one statement body on
            // one run and for another on the next. The work per file is a string split; the walk
            // over files is already parallel, and that is where the parallelism belongs.
            // A chunk that holds only comments is no statement, so it is dropped ahead of the counter:
            // numbering it would rename the methods of the statements below it.
            final var counter = new AtomicInteger(1);
            return splitStatements(splitter, skippedText)
                    .map(String::strip)
                    .filter(DefaultSqlStatementParser::containsSql)
                    .map(statement -> parseStatement(source, statement, counter.getAndIncrement()))
                    .toList()
                    .stream();
        } catch (final IOException exception) {
            errors.add(exception);
            logger.debug(ApplicationErrors.FILE_PARSING_FAILED, source);
            return Stream.empty();
        }
    }

    /**
     * Cuts a file into statements at every separator that is really a separator.
     *
     * <p>A {@code ;} inside a string literal or a comment is a character of that literal, not the end
     * of a statement: {@code select split_part(x, ';', 1) from t} is one statement, and splitting the
     * text as written turns it into two halves that are each invalid SQL. The separator is therefore
     * matched against {@link SqlText#maskLiteralsAndComments(String)}, which blanks those stretches
     * while keeping every offset, and the cuts are taken from the statement the author wrote.</p>
     */
    // visible for testing
    static Stream<String> splitStatements(final Pattern splitter, final String text) {
        final var matcher = splitter.matcher(SqlText.maskLiteralsAndComments(text));
        final var statements = new ArrayList<String>();
        var start = 0;
        while (matcher.find()) {
            statements.add(text.substring(start, matcher.start()));
            start = matcher.end();
        }
        statements.add(text.substring(start));
        return statements.stream();
    }

    // visible for testing
    Pattern getStatementSplitter(final String text) {
        final var customStatementSeparator = CUSTOM_SQL_STATEMENT_SEPARATOR.matcher(text);
        // Stripped because the pragma runs to the end of the line, and a space left there is not part
        // of the separator.
        return customStatementSeparator.find()
                ? splitter(customStatementSeparator.group(1).strip(), "the @yosql sqlStatementSeparator pragma")
                : defaultStatementSplitter;
    }

    /**
     * The separator is the text it says it is, not a pattern.
     *
     * <p>Every character anyone reaches for as a separator — {@code |}, {@code ;}, {@code .},
     * {@code /} — is a regular expression metacharacter, and the documented {@code |} example is the
     * worst of them: as a pattern it matches the empty string between every pair of characters, so a
     * file splits into one statement per character. Quoting the value makes the setting mean what its
     * name and its documentation say.</p>
     */
    private static Pattern splitter(final String separator, final String setting) {
        if (separator == null || separator.isEmpty()) {
            // Nothing to find, so the split would either never fire or fire everywhere.
            throw new UnusableStatementSeparatorException(setting, separator);
        }
        return Pattern.compile(Pattern.quote(separator));
    }

    /**
     * Drops the byte order mark an editor may have written at the start of the file.
     *
     * <p>Java's UTF-8 decoder hands it over as a character rather than eating it, and it lands in
     * front of the first line — so {@code -- name: findTenant} no longer starts with {@code --}, the
     * front matter is read as SQL, and the mark itself ends up inside the generated query
     * constant.</p>
     */
    private static String withoutByteOrderMark(final String rawText) {
        return rawText.isEmpty() || rawText.charAt(0) != BYTE_ORDER_MARK ? rawText : rawText.substring(1);
    }

    /**
     * Ends every line with a line feed, whatever the editor wrote.
     *
     * <p>A line comment is masked up to the next line feed, so in a file that ends its lines with a
     * carriage return alone the first {@code --} would hide everything below it. A separator that
     * spans lines is likewise written with line feeds and has to match a file from Windows.</p>
     */
    private static String withLineFeeds(final String text) {
        return LINE_ENDING.matcher(text).replaceAll(NEWLINE);
    }

    /**
     * Tells a statement from a chunk that holds nothing but comments.
     *
     * <p>The sentinel on a line of its own is masked when a comment is still open at the end of the
     * chunk. Databases disagree about where such a comment ends - they nest in PostgreSQL and do not
     * in MySQL - so it may hide a statement, and the chunk is kept.</p>
     */
    private static boolean containsSql(final String chunk) {
        final var masked = SqlText.maskLiteralsAndComments(chunk + NEWLINE + SENTINEL);
        return !SENTINEL.equals(masked.strip());
    }

    /**
     * Drops the licence header a file opens with.
     *
     * <p>Only a block comment, and only where the file starts. A {@code --} header cannot be told
     * apart from front matter — a licence line is as good a YAML mapping as {@code name: findTenant}
     * — so reading one would quietly turn a licence into configuration. A block comment further in
     * is left where it is, because that is where a vendor puts an optimizer hint.</p>
     */
    // visible for testing
    static String withoutHeader(final String rawText) {
        var text = rawText;
        while (true) {
            final var start = text.stripLeading();
            // `/*+` is a hint rather than a comment: it is addressed to the database and belongs to
            // the statement it opens, which is what the paragraph above promises and what dropping
            // every leading block comment took away.
            if (!start.startsWith(BLOCK_COMMENT_START) || start.startsWith(OPTIMIZER_HINT_START)) {
                return text;
            }
            final var end = start.indexOf(BLOCK_COMMENT_END);
            if (end < 0) {
                return text;
            }
            text = start.substring(end + BLOCK_COMMENT_END.length());
        }
    }

    // visible for testing
    SqlStatement parseStatement(
            final Path source,
            final String rawStatement,
            final int statementInFile) {
        final var yaml = new StringBuilder();
        final var sql = new StringBuilder();

        logger.trace(ParseLifecycle.STATEMENT_PARSING_STARTING, rawStatement);
        splitUpYamlAndSql(rawStatement, yaml::append, sql::append);

        final String rawYaml = yaml.toString();
        final String rawSqlStatement = sql.toString();
        logger.trace(ParseLifecycle.STATEMENT_YAML_FRONT_MATTER_PARSED, rawYaml);
        logger.trace(ParseLifecycle.STATEMENT_PARSED, rawSqlStatement);

        final var parameterIndices = SqlStatementParser.extractParameterIndices(rawSqlStatement);
        final var configuration = factory.createConfiguration(source, rawYaml, rawSqlStatement,
                parameterIndices, statementInFile);
        logger.debug(ParseLifecycle.STATEMENT_PARSING_FINISHED, source, configuration.name().orElse("unknown name"));

        return SqlStatement.builder()
                .setSourcePath(source)
                .setConfiguration(configuration)
                .setRawStatement(rawSqlStatement)
                .build();
    }

    /**
     * Front matter is the section a statement opens with, not every {@code --} line in it.
     *
     * <p>Once the SQL has started, a {@code --} line is a comment the author wrote about the query.
     * Reading those as configuration too meant that a note in the middle of a statement was either
     * invalid YAML — failing the build with a complaint about the note rather than about the
     * statement — or, worse, valid: {@code -- vendor: MySQL} written as a remark quietly became the
     * setting, and the line disappeared from the SQL either way.</p>
     *
     * <p>Blank lines, bare {@code --} lines and {@code --@yosql} pragmas carry no configuration and are
     * skipped in the front matter. Below it they stay, because a string literal may span lines, and
     * then each of them is part of the value the author wrote.</p>
     */
    private void splitUpYamlAndSql(
            final String rawStatement,
            final Consumer<String> yaml,
            final Consumer<String> sql) {
        try (final var reader = new StringReader(rawStatement);
             final var buffer = new BufferedReader(reader)) {
            var inFrontMatter = true;
            for (final var line : buffer.lines().toList()) {
                final var isComment = line.startsWith(SQL_COMMENT_PREFIX);
                if (inFrontMatter && (line.isBlank()
                        || line.stripLeading().startsWith(YOSQL_PRAGMA)
                        || SQL_COMMENT_PREFIX.equals(line.stripTrailing()))) {
                    continue;
                }
                if (!isComment) {
                    inFrontMatter = false;
                }
                if (inFrontMatter) {
                    yaml.accept(line.substring(2));
                    yaml.accept(NEWLINE);
                } else {
                    sql.accept(line);
                    sql.accept(NEWLINE);
                }
            }
        } catch (final IOException exception) {
            errors.add(exception);
        }
    }

}
