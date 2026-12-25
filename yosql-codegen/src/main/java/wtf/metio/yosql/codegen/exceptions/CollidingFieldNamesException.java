/*
 * SPDX-FileCopyrightText: The yosql Authors
 * SPDX-License-Identifier: 0BSD
 */
package wtf.metio.yosql.codegen.exceptions;

import java.io.Serial;
import java.util.List;

/**
 * Signals that a generated repository would declare two fields with the same name.
 *
 * <p>The fields of a repository are named after settings that never see each other: each statement's
 * name and vendor, the logger, the data source, the converters. Two of them can therefore arrive at
 * one name, and javac would reject the generated class with an error that names neither statement.</p>
 */
public final class CollidingFieldNamesException extends RuntimeException {

    @Serial
    private static final long serialVersionUID = 1L;

    public CollidingFieldNamesException(final String repository, final String field, final List<String> claimants) {
        super(("Repository %s would declare the field '%s' for each of %s. A statement's constant is its "
                + "name in upper snake case followed by its vendor, in which every character other than a "
                + "letter or digit becomes '_'. Rename one statement with 'name:' in its front matter, give "
                + "it a different vendor, or move it into another repository.")
                .formatted(repository, field, String.join(" and ", claimants)));
    }

}
