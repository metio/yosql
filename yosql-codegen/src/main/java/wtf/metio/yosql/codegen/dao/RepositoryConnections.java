/*
 * SPDX-FileCopyrightText: The yosql Authors
 * SPDX-License-Identifier: 0BSD
 */
package wtf.metio.yosql.codegen.dao;

import wtf.metio.yosql.models.immutables.RepositoriesConfiguration;
import wtf.metio.yosql.models.immutables.SqlConfiguration;
import wtf.metio.yosql.models.immutables.SqlStatement;

import java.util.List;

/**
 * Where a repository's connections come from.
 *
 * <p>The methods using a {@code DataSource}, the field holding it and the constructor parameter
 * filling it are written by different generators, and all of them have to agree about whether there
 * is one at all — a method reading a field nobody declared, a field nothing assigns, or a parameter
 * assigned to no field, is code that does not compile.</p>
 */
final class RepositoryConnections {

    private RepositoryConnections() {
        // utility class, call its static methods directly
    }

    /**
     * The connection shapes a statement is generated in: {@code TRUE} opens its own connection from
     * the repository's {@code DataSource}, {@code FALSE} takes one from the caller.
     *
     * <p>Where a statement gets its connection is a property of the call site rather than of the
     * statement: the same query is read on its own by one caller and inside a transaction another
     * caller already opened by the next. Both shapes are therefore generated as overloads of one
     * name, and {@code createConnection} only decides which one exists when that is turned off. For
     * both settings, a statement's front matter decides before the repository-wide value does.</p>
     */
    static List<Boolean> shapes(
            final RepositoriesConfiguration repositories,
            final SqlConfiguration configuration) {
        if (configuration.generateConnectionOverloads().orElse(repositories.generateConnectionOverloads())) {
            return List.of(Boolean.TRUE, Boolean.FALSE);
        }
        return List.of(configuration.createConnection().orElse(repositories.createConnection()));
    }

    /**
     * Whether the repository has a method that opens its own connection.
     *
     * <p>A repository whose statements all take a connection from the caller has nothing to do with
     * a {@code DataSource} and is not given one.</p>
     */
    static boolean needsDataSource(
            final RepositoriesConfiguration repositories,
            final List<SqlStatement> statements) {
        // Vendor variants sharing a method are not merged first: a merged method only opens a
        // connection when one of its variants does, so none is ever left without its DataSource.
        return statements.stream()
                .map(SqlStatement::getConfiguration)
                .anyMatch(configuration -> shapes(repositories, configuration).contains(Boolean.TRUE));
    }

}
