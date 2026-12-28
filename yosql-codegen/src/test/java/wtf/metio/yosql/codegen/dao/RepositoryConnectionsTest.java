/*
 * SPDX-FileCopyrightText: The yosql Authors
 * SPDX-License-Identifier: 0BSD
 */

package wtf.metio.yosql.codegen.dao;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import wtf.metio.yosql.internals.testing.configs.RepositoriesConfigurations;
import wtf.metio.yosql.internals.testing.configs.SqlConfigurations;
import wtf.metio.yosql.models.immutables.RepositoriesConfiguration;
import wtf.metio.yosql.models.immutables.SqlConfiguration;

import java.util.List;
import java.util.Optional;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

@DisplayName("RepositoryConnections")
class RepositoryConnectionsTest {

    private static final RepositoriesConfiguration WITH_OVERLOADS = RepositoriesConfigurations.defaults();
    private static final RepositoriesConfiguration WITHOUT_OVERLOADS =
            RepositoriesConfigurations.withoutConnectionOverloads();

    private static SqlConfiguration statement(
            final Optional<Boolean> overloads,
            final Optional<Boolean> createConnection) {
        return SqlConfiguration.copyOf(SqlConfigurations.sqlConfiguration())
                .withGenerateConnectionOverloads(overloads)
                .withCreateConnection(createConnection);
    }

    private static boolean needsDataSource(
            final RepositoriesConfiguration repositories,
            final SqlConfiguration... configurations) {
        return RepositoryConnections.needsDataSource(repositories,
                Stream.of(configurations).map(SqlConfigurations::sqlStatement).toList());
    }

    @Nested
    @DisplayName("shapes")
    class Shapes {

        @Test
        @DisplayName("front matter turns overloads on")
        void shouldOptIn() {
            assertEquals(List.of(true, false), RepositoryConnections.shapes(
                    WITHOUT_OVERLOADS, statement(Optional.of(true), Optional.of(false))));
        }

        @Test
        @DisplayName("front matter turns overloads off")
        void shouldOptOut() {
            assertAll(
                    () -> assertEquals(List.of(true), RepositoryConnections.shapes(
                            WITH_OVERLOADS, statement(Optional.of(false), Optional.of(true)))),
                    () -> assertEquals(List.of(false), RepositoryConnections.shapes(
                            WITH_OVERLOADS, statement(Optional.of(false), Optional.of(false)))));
        }

        @Test
        @DisplayName("the repository decides what the front matter leaves out")
        void shouldFallBackToTheRepository() {
            final var unset = statement(Optional.empty(), Optional.empty());
            final var givenConnection = RepositoriesConfiguration.copyOf(WITHOUT_OVERLOADS)
                    .withCreateConnection(false);

            assertAll(
                    () -> assertEquals(List.of(true, false), RepositoryConnections.shapes(WITH_OVERLOADS, unset)),
                    () -> assertEquals(List.of(true), RepositoryConnections.shapes(WITHOUT_OVERLOADS, unset)),
                    () -> assertEquals(List.of(false), RepositoryConnections.shapes(givenConnection, unset)));
        }

    }

    @Nested
    @DisplayName("needsDataSource")
    class NeedsDataSource {

        @Test
        @DisplayName("not when every statement opts out and takes a connection")
        void shouldNotNeedOneWhenEveryStatementOptsOut() {
            final var optedOut = statement(Optional.of(false), Optional.of(false));

            assertFalse(needsDataSource(WITH_OVERLOADS, optedOut, optedOut));
        }

        @Test
        @DisplayName("not when overloads are off and every statement takes a connection")
        void shouldNotNeedOneWithoutOverloads() {
            assertFalse(needsDataSource(WITHOUT_OVERLOADS, statement(Optional.empty(), Optional.of(false))));
        }

        @Test
        @DisplayName("when a single statement opts in")
        void shouldNeedOneForAnOptedInStatement() {
            assertTrue(needsDataSource(WITHOUT_OVERLOADS,
                    statement(Optional.empty(), Optional.of(false)),
                    statement(Optional.of(true), Optional.of(false))));
        }

        @Test
        @DisplayName("when a single statement opens its own connection")
        void shouldNeedOneForAnOpeningStatement() {
            assertTrue(needsDataSource(WITHOUT_OVERLOADS,
                    statement(Optional.empty(), Optional.of(false)),
                    statement(Optional.empty(), Optional.of(true))));
        }

    }

}
