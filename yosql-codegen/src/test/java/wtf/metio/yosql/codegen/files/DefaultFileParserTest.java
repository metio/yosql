/*
 * SPDX-FileCopyrightText: The yosql Authors
 * SPDX-License-Identifier: 0BSD
 */

package wtf.metio.yosql.codegen.files;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import wtf.metio.yosql.codegen.logging.LoggingObjectMother;
import wtf.metio.yosql.codegen.orchestration.OrchestrationObjectMother;
import wtf.metio.yosql.internals.testing.configs.ConverterConfigurations;
import wtf.metio.yosql.internals.testing.configs.FilesConfigurations;
import wtf.metio.yosql.internals.testing.configs.RepositoriesConfigurations;
import wtf.metio.yosql.models.immutables.FilesConfiguration;
import wtf.metio.yosql.models.immutables.SqlStatement;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.IntStream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertIterableEquals;

@DisplayName("DefaultFileParser")
class DefaultFileParserTest {

    // An explicit repository keeps the naming configurer, which is set up with another input
    // directory, out of the way; what is under test is which files are read and in what order.
    private static final String SQL = "-- repository: com.example.persistence.PersonRepository\n"
            + "select * from person\n;\n";

    @TempDir
    Path directory;

    private static FileParser parser(final Path input) {
        final var files = FilesConfiguration.copyOf(FilesConfigurations.defaults()).withInputBaseDirectory(input);
        final var statements = new DefaultSqlStatementParser(
                LoggingObjectMother.logger(),
                FilesObjectMother.sqlConfigurationFactory(
                        RepositoriesConfigurations.defaults(),
                        ConverterConfigurations.withConverters()),
                files,
                OrchestrationObjectMother.executionErrors());
        return new DefaultFileParser(
                LoggingObjectMother.logger(),
                files,
                OrchestrationObjectMother.executionErrors(),
                statements);
    }

    @Test
    @DisplayName("reads the files of an input directory that is itself a symlink")
    void shouldFollowSymlinkedInputDirectory() throws IOException {
        final var real = Files.createDirectories(directory.resolve("real-sql/person"));
        Files.writeString(real.resolve("findPerson.sql"), SQL);
        final var link = Files.createSymbolicLink(directory.resolve("yosql"), directory.resolve("real-sql"));

        final var statements = parser(link).parseFiles();

        assertEquals(1, statements.size());
        // Repository names are derived relative to the configured directory, so paths stay under it.
        assertEquals(link.resolve("person/findPerson.sql"), statements.getFirst().getSourcePath());
    }

    @Test
    @DisplayName("processes files sorted by path, whatever order the filesystem lists them in")
    void shouldProcessFilesInSortedOrder() throws IOException {
        // Created in reverse, and many of them, so a filesystem that lists by creation or by hash
        // almost never hands them out sorted by chance.
        final var names = IntStream.range(0, 64)
                .mapToObj("query%02d.sql"::formatted)
                .toList()
                .reversed();
        final var repository = Files.createDirectories(directory.resolve("person"));
        for (final var name : names) {
            Files.writeString(repository.resolve(name), SQL);
        }

        final List<Path> paths = parser(directory).parseFiles().stream()
                .map(SqlStatement::getSourcePath)
                .toList();

        assertIterableEquals(paths.stream().sorted().toList(), paths);
        assertEquals(64, paths.size());
    }

}
