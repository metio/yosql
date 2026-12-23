/*
 * SPDX-FileCopyrightText: The yosql Authors
 * SPDX-License-Identifier: 0BSD
 */
package wtf.metio.yosql.codegen.orchestration;

import wtf.metio.yosql.models.configuration.GeneratedNames;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

/**
 * Whether YoSQL wrote a file, for everything that is about to replace or delete one.
 *
 * <p>What every generated file carries and nothing else does is the {@code @Generated} annotation
 * together with the value it names the tool by. Both, rather than the value alone: the value is an
 * ordinary string that any file is free to mention — a test fixture about this generator, a README
 * quoted into a constant — and a file that mentions it is not one we wrote.</p>
 *
 * <p>Read as ISO-8859-1, which decodes any byte sequence rather than refusing one. Both strings are
 * ASCII, so they are found in a file of any encoding that agrees with ASCII, and a file in one that
 * does not is not one we wrote, since generated files are written as UTF-8.</p>
 */
final class GeneratedFiles {

    private static final String MARKER = '"' + GeneratedNames.GENERATOR + '"';
    private static final String GENERATED_ANNOTATION = "javax.annotation.processing.Generated";

    static boolean writtenByUs(final Path file) {
        try {
            final var contents = Files.readString(file, StandardCharsets.ISO_8859_1);
            return contents.contains(MARKER) && contents.contains(GENERATED_ANNOTATION);
        } catch (final IOException exception) {
            // A file that cannot be read cannot be shown to be ours, so it is neither overwritten
            // nor deleted: the collision check names it, and stale-output removal leaves it be.
            return false;
        }
    }

    private GeneratedFiles() {
    }

}
