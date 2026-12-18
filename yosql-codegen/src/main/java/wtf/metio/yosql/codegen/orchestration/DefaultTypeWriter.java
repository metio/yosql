/*
 * SPDX-FileCopyrightText: The yosql Authors
 * SPDX-License-Identifier: 0BSD
 */
package wtf.metio.yosql.codegen.orchestration;

import com.palantir.javapoet.JavaFile;
import org.slf4j.cal10n.LocLogger;
import wtf.metio.yosql.codegen.lifecycle.ApplicationErrors;
import wtf.metio.yosql.codegen.lifecycle.WriteLifecycle;
import wtf.metio.yosql.models.immutables.FilesConfiguration;
import wtf.metio.yosql.models.immutables.PackagedTypeSpec;

import wtf.metio.yosql.models.configuration.GeneratedNames;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

public final class DefaultTypeWriter implements TypeWriter {

    private final LocLogger logger;
    private final FilesConfiguration fileConfiguration;
    private final ExecutionErrors errors;

    /**
     * What this run put on disk. Concurrent because the types are written from a parallel stream.
     * Emptied once {@link #removeStaleOutput()} has recorded it, because a writer outlives the run:
     * a type the previous run wrote is not one this run wrote, and keeping it would keep its file.
     */
    private final Set<Path> written = ConcurrentHashMap.newKeySet();

    /**
     * What every generated file carries and nothing else does: the {@code @Generated} annotation and
     * the value it names the tool by.
     *
     * <p>Both, rather than the value alone. The value is an ordinary string that any file is free to
     * mention — a test fixture about this generator, a README quoted into a constant — and a file
     * that mentions it is not one we wrote, nor one to delete.</p>
     */
    private static final String MARKER = '"' + GeneratedNames.GENERATOR + '"';
    private static final String GENERATED_ANNOTATION = "javax.annotation.processing.Generated";

    /**
     * The directory inside the output directory that holds, per configuration, what it wrote last.
     */
    private static final String RECORD_DIRECTORY = ".yosql";

    public DefaultTypeWriter(
            final LocLogger logger,
            final FilesConfiguration fileConfiguration,
            final ExecutionErrors errors) {
        this.logger = logger;
        this.fileConfiguration = fileConfiguration;
        this.errors = errors;
    }

    @Override
    public void writeType(final PackagedTypeSpec typeSpec) {
        try {
            JavaFile.builder(typeSpec.getPackageName(), typeSpec.getType())
                    .build()
                    .writeTo(fileConfiguration.outputBaseDirectory());
            written.add(locationOf(typeSpec));
            logger.debug(WriteLifecycle.FILE_WRITE_FINISHED,
                    fileConfiguration.outputBaseDirectory(),
                    typeSpec.getPackageName().replace(".", "/"),
                    typeSpec.getType().name());
        } catch (final IOException exception) {
            errors.add(exception);
            logger.error(ApplicationErrors.FILE_WRITE_FAILED,
                    typeSpec.getPackageName(),
                    typeSpec.getType().name(),
                    fileConfiguration.outputBaseDirectory());
        }
    }

    @Override
    public void removeStaleOutput() {
        final var output = fileConfiguration.outputBaseDirectory().toAbsolutePath().normalize();
        if (!Files.isDirectory(output)) {
            return;
        }
        final var record = recordOf(output);
        try {
            for (final var file : previouslyWritten(output, record)) {
                if (!written.contains(file) && Files.isRegularFile(file) && wasGeneratedByUs(file)) {
                    Files.delete(file);
                    logger.debug(WriteLifecycle.FILE_DELETE_FINISHED, file);
                }
            }
            remember(output, record);
            written.clear();
        } catch (final IOException exception) {
            errors.add(exception);
        }
    }

    /**
     * Where this configuration keeps the list of files it wrote, inside the output directory it wrote
     * them to. Keyed by the input directory, because that is what tells two configurations sharing
     * an output directory apart: each reads its own {@code .sql} files. The key is the input
     * directory relative to the output directory, so moving or copying the whole project does not
     * lose the record.
     */
    private Path recordOf(final Path output) {
        final var input = fileConfiguration.inputBaseDirectory().toAbsolutePath().normalize();
        String key;
        try {
            key = output.relativize(input).toString().replace('\\', '/');
        } catch (final IllegalArgumentException differentRoots) {
            key = input.toString();
        }
        try {
            final var digest = MessageDigest.getInstance("SHA-256").digest(key.getBytes(StandardCharsets.UTF_8));
            return output.resolve(RECORD_DIRECTORY).resolve(HexFormat.of().formatHex(digest) + ".files");
        } catch (final NoSuchAlgorithmException exception) {
            // Every Java platform is required to support SHA-256.
            throw new IllegalStateException(exception);
        }
    }

    /**
     * The files the previous run of this configuration wrote. Nothing when there was none, so a
     * configuration never removes output it cannot show to be its own. A line naming anything outside
     * the output directory is ignored rather than followed.
     */
    private static List<Path> previouslyWritten(final Path output, final Path record) throws IOException {
        if (!Files.isRegularFile(record)) {
            return List.of();
        }
        return Files.readAllLines(record, StandardCharsets.UTF_8).stream()
                .filter(line -> !line.isBlank())
                .map(line -> output.resolve(line).normalize())
                .filter(file -> file.startsWith(output) && !file.equals(output))
                .toList();
    }

    /**
     * Replaces the record with what this run wrote. Written beside the record and moved over it, so
     * an interrupted run leaves the previous record rather than half of a new one.
     */
    private void remember(final Path output, final Path record) throws IOException {
        Files.createDirectories(record.getParent());
        final var lines = written.stream()
                .map(file -> output.relativize(file).toString().replace('\\', '/'))
                .sorted()
                .toList();
        final var next = record.resolveSibling(record.getFileName() + ".tmp");
        Files.write(next, lines, StandardCharsets.UTF_8);
        Files.move(next, record, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
    }

    private Path locationOf(final PackagedTypeSpec typeSpec) {
        var location = fileConfiguration.outputBaseDirectory();
        for (final var part : typeSpec.getPackageName().split("\\.")) {
            if (!part.isEmpty()) {
                location = location.resolve(part);
            }
        }
        return location.resolve(typeSpec.getType().name() + ".java").toAbsolutePath().normalize();
    }

    /**
     * Whether the file says YoSQL wrote it. Read rather than assumed from the record of the previous
     * run: that record says where a generated file was, and somebody may have put their own source
     * at the same path since. Deleting it would be far worse than leaving a stale class.
     *
     * <p>Read as ISO-8859-1, which decodes any byte sequence rather than refusing one. The marker is
     * ASCII, so it is found in a file of any encoding that agrees with ASCII — and a file that does
     * not is not one we wrote. Decoding strictly as UTF-8 would fail the whole run on a single
     * Latin-1 source, after the generated types were already on disk.</p>
     */
    private static boolean wasGeneratedByUs(final Path file) {
        try {
            final var contents = Files.readString(file, StandardCharsets.ISO_8859_1);
            return contents.contains(MARKER) && contents.contains(GENERATED_ANNOTATION);
        } catch (final IOException exception) {
            // Unreadable is not a reason to delete, nor a reason to stop: the file stays, and so does
            // everything this run has already written.
            return false;
        }
    }

}
