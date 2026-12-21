/*
 * SPDX-FileCopyrightText: The yosql Authors
 * SPDX-License-Identifier: 0BSD
 */
package wtf.metio.yosql.codegen.exceptions;

import java.io.Serial;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * Signals that several components of a result row type read the same column. The converter would
 * compile and copy one value into every one of them, so the row it builds would be wrong without
 * anything failing. Two components of one nested type are the usual cause, since nesting adds no
 * prefix to the column a component reads.
 */
public final class RepeatedColumnClaimException extends RuntimeException {

    @Serial
    private static final long serialVersionUID = 1L;

    public RepeatedColumnClaimException(
            final Path source,
            final String statement,
            final String resultRowType,
            final Map<String, List<String>> pathsByColumn) {
        super(("Statement '%s' in %s cannot be mapped to %s, because several components read one column: %s. "
                + "Give each component a column of its own under 'resultRowColumns', and alias the "
                + "columns in the select to match.")
                .formatted(statement, source, resultRowType, pathsByColumn.entrySet().stream()
                        .map(entry -> "'%s' by %s".formatted(entry.getKey(), String.join(", ", entry.getValue())))
                        .collect(Collectors.joining("; "))));
    }

}
