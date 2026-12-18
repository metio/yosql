/*
 * SPDX-FileCopyrightText: The yosql Authors
 * SPDX-License-Identifier: 0BSD
 */

package wtf.metio.yosql.codegen.files;

import org.slf4j.cal10n.LocLogger;
import wtf.metio.yosql.codegen.lifecycle.ApplicationErrors;
import wtf.metio.yosql.codegen.lifecycle.FileLifecycle;
import wtf.metio.yosql.codegen.orchestration.ExecutionErrors;
import wtf.metio.yosql.models.immutables.FilesConfiguration;
import wtf.metio.yosql.models.immutables.SqlStatement;

import java.io.IOException;
import java.nio.file.Files;
import java.util.List;

/**
 * Default SQL file parser that starts at {@link FilesConfiguration#inputBaseDirectory()
 * the given source}, walks into every subdirectory and returns all statements found in
 * {@link FilesConfiguration#sqlFilesSuffix() .sql files}.
 */
public final class DefaultFileParser implements FileParser {

    private final LocLogger logger;
    private final FilesConfiguration fileConfiguration;
    private final ExecutionErrors errors;
    private final SqlStatementParser statementParser;

    public DefaultFileParser(
            final LocLogger logger,
            final FilesConfiguration fileConfiguration,
            final ExecutionErrors errors,
            final SqlStatementParser statementParser) {
        this.logger = logger;
        this.fileConfiguration = fileConfiguration;
        this.errors = errors;
        this.statementParser = statementParser;
    }

    @Override
    public List<SqlStatement> parseFiles() {
        final var source = fileConfiguration.inputBaseDirectory();
        logger.trace(FileLifecycle.READ_FILES, source);

        // Not FOLLOW_LINKS: a symlink pointing at one of its own parents makes the walk
        // never finish, and a build that hangs says less than one that misses a linked directory.
        // Without it, a walk does not descend into a start that is itself a link, so the walk
        // starts at the resolved directory and maps every path back under the configured one,
        // against which repository names and stale output are computed.
        try {
            final var start = source.toRealPath();
            try (final var files = Files.walk(start)) {
                // Sorted, because same-named statements merge first-wins: listing order differs
                // between filesystems, and the generated code must not.
                final var paths = files
                        .map(path -> source.resolve(start.relativize(path)))
                        .peek(path -> logger.trace(FileLifecycle.ENCOUNTER_FILE, path))
                        .filter(Files::isRegularFile)
                        .filter(path -> path.toString().endsWith(fileConfiguration.sqlFilesSuffix()))
                        .sorted()
                        .toList();
                return paths.parallelStream()
                        .peek(path -> logger.trace(FileLifecycle.CONSIDER_FILE, path))
                        .flatMap(statementParser::parse)
                        .toList();
            }
        } catch (final IOException | SecurityException exception) {
            logger.error(ApplicationErrors.READ_FILES_FAILED, exception.getLocalizedMessage());
            errors.add(exception);
            return List.of();
        }
    }

}
