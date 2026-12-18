/*
 * SPDX-FileCopyrightText: The yosql Authors
 * SPDX-License-Identifier: 0BSD
 */

package wtf.metio.yosql.codegen.dao;

import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import wtf.metio.yosql.internals.testing.configs.SqlConfigurations;
import wtf.metio.yosql.models.configuration.ReturningMode;
import wtf.metio.yosql.models.configuration.SqlStatementType;
import wtf.metio.yosql.models.immutables.SqlConfiguration;

/**
 * Methods that always open a {@link java.sql.PreparedStatement} or {@link java.sql.CallableStatement} must execute it
 * without passing the query again, whatever usePreparedStatement says: JDBC requires {@code execute(String)} and
 * {@code executeQuery(String)} to throw on those statements.
 */
@DisplayName("Methods that always prepare their statement")
class PreparedStatementExecutionTest {

    @ParameterizedTest
    @EnumSource(value = ReturningMode.class, names = {"NONE", "SINGLE", "MULTIPLE"})
    @DisplayName("call methods execute the callable statement without the query")
    void callMethods(final ReturningMode mode) {
        final var code = DaoObjectMother.callMethodGenerator()
                .callMethod(SqlConfiguration.copyOf(SqlConfigurations.sqlConfiguration())
                        .withType(SqlStatementType.CALLING)
                        .withReturningMode(mode)
                        .withUsePreparedStatement(false)
                        .withCreateConnection(true), SqlConfigurations.sqlStatement())
                .toString();
        Assertions.assertTrue(code.contains("connection.prepareCall(query)"), code);
        Assertions.assertTrue(code.contains("statement.executeQuery()"), code);
        Assertions.assertFalse(code.contains("statement.executeQuery(query)"), code);
    }

    @Test
    @DisplayName("write methods returning a cursor execute the prepared statement without the query")
    void writeCursor() {
        final var code = DaoObjectMother.writeMethodGenerator()
                .writeMethod(SqlConfiguration.copyOf(SqlConfigurations.sqlConfiguration())
                        .withType(SqlStatementType.WRITING)
                        .withReturningMode(ReturningMode.CURSOR)
                        .withUsePreparedStatement(false)
                        .withCreateConnection(true), SqlConfigurations.sqlStatement())
                .toString();
        Assertions.assertTrue(code.contains("connection.prepareStatement(query)"), code);
        Assertions.assertTrue(code.contains("statement.execute()"), code);
        Assertions.assertFalse(code.contains("statement.execute(query)"), code);
    }

}
