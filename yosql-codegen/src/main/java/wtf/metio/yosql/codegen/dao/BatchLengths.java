/*
 * SPDX-FileCopyrightText: The yosql Authors
 * SPDX-License-Identifier: 0BSD
 */
package wtf.metio.yosql.codegen.dao;

import com.palantir.javapoet.CodeBlock;
import wtf.metio.yosql.codegen.exceptions.MissingParameterNameException;
import wtf.metio.yosql.models.immutables.SqlConfiguration;

/**
 * The check that a batch's parameter arrays are equally long.
 *
 * <p>A batch binds one element of every array per row and counts its rows by the first array, so a
 * longer array would lose its tail without a word and a shorter one would fail half-way through a
 * prepared batch. The check runs before a connection is taken, so a call that cannot be executed as
 * written touches no database.</p>
 *
 * <p>A null array is not checked separately: reading its length throws a
 * {@link NullPointerException}, which here happens before the connection is taken as well.</p>
 */
final class BatchLengths {

    private BatchLengths() {
        // utility class, call #guard() directly
    }

    /**
     * @return one comparison with the first array per further parameter, and nothing for a statement
     *         with fewer than two parameters.
     */
    static CodeBlock guard(final SqlConfiguration configuration) {
        final var names = configuration.parameters().stream()
                .map(parameter -> parameter.name().orElseThrow(MissingParameterNameException::new))
                .distinct()
                .toList();
        final var builder = CodeBlock.builder();
        if (names.size() < 2) {
            return builder.build();
        }
        final var first = names.getFirst();
        for (final var name : names.subList(1, names.size())) {
            builder.beginControlFlow("if ($N.length != $N.length)", name, first)
                    .addStatement("throw new $T($S + $N.length + $S + $N.length + $S)",
                            IllegalArgumentException.class,
                            "'" + name + "' has ", name,
                            " elements but '" + first + "' has ", first,
                            ": a batch binds one element of each array per row, so all of them must be equally long.")
                    .endControlFlow();
        }
        return builder.build();
    }

}
