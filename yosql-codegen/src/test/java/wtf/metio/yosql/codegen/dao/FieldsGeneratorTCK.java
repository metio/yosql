/*
 * SPDX-FileCopyrightText: The yosql Authors
 * SPDX-License-Identifier: 0BSD
 */

package wtf.metio.yosql.codegen.dao;

import com.palantir.javapoet.FieldSpec;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import wtf.metio.yosql.internals.testing.configs.SqlConfigurations;
import wtf.metio.yosql.models.immutables.SqlConfiguration;

import javax.lang.model.SourceVersion;
import java.util.List;
import java.util.stream.Collectors;
import java.util.stream.StreamSupport;

/**
 * Verifies that {@link FieldsGenerator}s work correctly.
 */
public abstract class FieldsGeneratorTCK {

    abstract FieldsGenerator generator();

    /**
     * @return A {@link FieldsGenerator} that generates one method per statement, so that a
     *         repository whose statements all take a given connection has no {@code DataSource}
     *         field.
     */
    abstract FieldsGenerator generatorWithoutConnectionOverloads();

    abstract String staticInitializerExpectation();

    abstract String asFieldsExpectations();

    abstract String asFieldsWithCustomConverterExpectations();

    abstract String asFieldsWithMultipleStatementsExpectations();

    abstract String asFieldsWithMultipleStatementsAndCustomConverterExpectations();

    abstract String asFieldsWithMultipleStatementsAndMixedConverterExpectations();

    abstract String asFieldsWithGivenConnectionsExpectations();

    @Test
    final void staticInitializer() {
        final var staticInitializer = generator().staticInitializer(SqlConfigurations.sqlStatement());
        Assumptions.assumeTrue(staticInitializer.isPresent());
        Assertions.assertEquals(
                staticInitializerExpectation(),
                staticInitializer.get().toString(),
                "The generated static initializer does not match expectation");
    }

    @Test
    final void asFields() {
        assertFields(
                asFieldsExpectations(),
                generator().asFields(SqlConfigurations.sqlStatement()));
    }

    @Test
    final void asFieldsWithCustomConverter() {
        assertFields(
                asFieldsWithCustomConverterExpectations(),
                generator().asFields(SqlConfigurations.sqlStatementWithCustomConverter()));
    }

    @Test
    final void asFieldsWithMultipleStatements() {
        assertFields(
                asFieldsWithMultipleStatementsExpectations(),
                generator().asFields(SqlConfigurations.sqlStatements()));
    }

    @Test
    final void asFieldsWithMultipleStatementsAndCustomConverter() {
        assertFields(
                asFieldsWithMultipleStatementsAndCustomConverterExpectations(),
                generator().asFields(SqlConfigurations.sqlStatementsWithCustomConverter()));
    }

    @Test
    final void asFieldsWithMultipleStatementsAndMixedConverter() {
        assertFields(
                asFieldsWithMultipleStatementsAndMixedConverterExpectations(),
                generator().asFields(SqlConfigurations.sqlStatementsWithMixedConverter()));
    }

    @Test
    final void asFieldsWithGivenConnections() {
        assertFields(
                asFieldsWithGivenConnectionsExpectations(),
                generatorWithoutConnectionOverloads().asFields(List.of(SqlConfigurations.sqlStatement(
                        SqlConfiguration.copyOf(SqlConfigurations.sqlConfiguration())
                                .withCreateConnection(false)))));
    }

    private static void assertFields(final String expectedValue, final Iterable<FieldSpec> fields) {
        Assertions.assertEquals(expectedValue, StreamSupport.stream(fields.spliterator(), false)
                .map(Object::toString)
                .collect(Collectors.joining("\n")));
    }

    @Test
    final void constantSqlStatementFieldName() {
        // given
        final var config = SqlConfiguration.builder().setName("test").build();

        // when
        final var constant = generator().constantSqlStatementFieldName(config);

        // then
        Assertions.assertEquals("""
                TEST""", constant);
    }

    @Test
    final void constantSqlStatementFieldNameWithVendor() {
        // given
        final var config = SqlConfiguration.builder().setName("test").setVendor("MyDB").build();

        // when
        final var constant = generator().constantSqlStatementFieldName(config);

        // then
        Assertions.assertEquals("""
                TEST_MYDB""", constant);
    }

    @Test
    final void constantSqlStatementFieldNameWithSlashInVendor() {
        final var config = SqlConfiguration.builder().setName("test").setVendor("DB2/LINUXX8664").build();
        Assertions.assertEquals("TEST_DB2_LINUXX8664", generator().constantSqlStatementFieldName(config));
    }

    @Test
    final void constantSqlStatementFieldNameWithDashInVendor() {
        final var config = SqlConfiguration.builder().setName("test").setVendor("My-DB").build();
        Assertions.assertEquals("TEST_MY_DB", generator().constantSqlStatementFieldName(config));
    }

    @ParameterizedTest
    @ValueSource(strings = {"DB2/LINUXX8664", "My-DB", "a.b", "\u00dcn\u00ef C\u00f6d\u00e9"})
    final void constantSqlStatementFieldNameIsAnIdentifierForAnyVendor(final String vendor) {
        final var config = SqlConfiguration.builder().setName("test").setVendor(vendor).build();
        final var constant = generator().constantSqlStatementFieldName(config);
        Assertions.assertTrue(SourceVersion.isIdentifier(constant) && !SourceVersion.isKeyword(constant), constant);
    }

    @Test
    final void constantRawSqlStatementFieldName() {
        // given
        final var config = SqlConfiguration.builder().setName("test").build();

        // when
        final var constant = generator().constantRawSqlStatementFieldName(config);

        // then
        Assertions.assertEquals("""
                TEST_RAW""", constant);
    }

    @Test
    final void constantRawSqlStatementFieldNameWithVendor() {
        // given
        final var config = SqlConfiguration.builder().setName("test").setVendor("MyDB").build();

        // when
        final var constant = generator().constantRawSqlStatementFieldName(config);

        // then
        Assertions.assertEquals("""
                TEST_MYDB_RAW""", constant);
    }

    @Test
    final void constantSqlStatementParameterIndexFieldName() {
        // given
        final var config = SqlConfiguration.builder().setName("test").build();

        // when
        final var constant = generator().constantSqlStatementParameterIndexFieldName(config);

        // then
        Assertions.assertEquals("""
                TEST_INDEX""", constant);
    }

    @Test
    final void constantSqlStatementParameterIndexFieldNameWithVendor() {
        // given
        final var config = SqlConfiguration.builder().setName("test").setVendor("MyDB").build();

        // when
        final var constant = generator().constantSqlStatementParameterIndexFieldName(config);

        // then
        Assertions.assertEquals("""
                TEST_MYDB_INDEX""", constant);
    }

}
