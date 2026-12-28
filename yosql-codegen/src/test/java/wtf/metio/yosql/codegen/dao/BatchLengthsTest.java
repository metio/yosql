/*
 * SPDX-FileCopyrightText: The yosql Authors
 * SPDX-License-Identifier: 0BSD
 */

package wtf.metio.yosql.codegen.dao;

import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import wtf.metio.yosql.internals.testing.configs.SqlConfigurations;
import wtf.metio.yosql.models.configuration.SqlParameter;
import wtf.metio.yosql.models.immutables.SqlConfiguration;

@DisplayName("the length check of a batch")
class BatchLengthsTest {

    @Test
    @DisplayName("compares the second array with the first")
    void twoParameters() {
        Assertions.assertEquals("""
                if (id.length != test.length) {
                  throw new java.lang.IllegalArgumentException("'id' has " + id.length + " elements but 'test' has " + test.length + ": a batch binds one element of each array per row, so all of them must be equally long.");
                }
                """, guard(SqlConfigurations.testParameter(), SqlConfigurations.idParameter()));
    }

    @Test
    @DisplayName("compares every further array with the first")
    void threeParameters() {
        Assertions.assertEquals("""
                if (id.length != test.length) {
                  throw new java.lang.IllegalArgumentException("'id' has " + id.length + " elements but 'test' has " + test.length + ": a batch binds one element of each array per row, so all of them must be equally long.");
                }
                if (idOther.length != test.length) {
                  throw new java.lang.IllegalArgumentException("'idOther' has " + idOther.length + " elements but 'test' has " + test.length + ": a batch binds one element of each array per row, so all of them must be equally long.");
                }
                """, guard(SqlConfigurations.testParameter(), SqlConfigurations.idParameter(),
                SqlConfigurations.idOtherParameter()));
    }

    @Test
    @DisplayName("is absent for a single array")
    void singleParameter() {
        Assertions.assertEquals("", guard(SqlConfigurations.testParameter()));
    }

    @Test
    @DisplayName("is absent without parameters")
    void withoutParameters() {
        Assertions.assertEquals("", guard());
    }

    @Test
    @DisplayName("compares a parameter listed twice only once")
    void repeatedParameter() {
        Assertions.assertEquals(
                guard(SqlConfigurations.testParameter(), SqlConfigurations.idParameter()),
                guard(SqlConfigurations.testParameter(), SqlConfigurations.idParameter(),
                        SqlConfigurations.idParameter()));
    }

    private static String guard(final SqlParameter... parameters) {
        return BatchLengths.guard(SqlConfiguration.copyOf(SqlConfigurations.sqlConfiguration())
                .withParameters(parameters)).toString();
    }

}
