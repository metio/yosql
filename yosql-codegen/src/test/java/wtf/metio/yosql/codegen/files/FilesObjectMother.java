/*
 * SPDX-FileCopyrightText: The yosql Authors
 * SPDX-License-Identifier: 0BSD
 */

package wtf.metio.yosql.codegen.files;

import wtf.metio.yosql.codegen.logging.LoggingObjectMother;
import wtf.metio.yosql.codegen.orchestration.ExecutionErrors;
import wtf.metio.yosql.codegen.orchestration.OrchestrationObjectMother;
import wtf.metio.yosql.internals.testing.configs.FilesConfigurations;
import wtf.metio.yosql.codegen.records.JavaSourceParser;
import wtf.metio.yosql.codegen.records.RecordConverterNames;
import wtf.metio.yosql.codegen.records.RecordScanner;
import wtf.metio.yosql.models.immutables.ConverterConfiguration;
import wtf.metio.yosql.models.immutables.RepositoriesConfiguration;

/**
 * Object mother for classes in the .files package.
 */
public final class FilesObjectMother {

    public static MethodSettingsConfigurer methodSettingsConfigurer(final RepositoriesConfiguration repositories) {
        return new DefaultMethodSettingsConfigurer(repositories);
    }

    public static MethodNameConfigurer methodNameConfigurer(final RepositoriesConfiguration repositories) {
        return new DefaultMethodNameConfigurer(LoggingObjectMother.logger(), repositories);
    }

    public static MethodApiConfigurer methodApiConfigurer(final RepositoriesConfiguration repositories) {
        return new DefaultMethodApiConfigurer(repositories);
    }

    public static MethodParameterConfigurer methodParameterConfigurer() {
        return new DefaultMethodParameterConfigurer(
                LoggingObjectMother.logger(),
                OrchestrationObjectMother.executionErrors(),
                LoggingObjectMother.messages(),
                new RecordScanner(FilesConfigurations.defaults(), new JavaSourceParser()),
                wtf.metio.yosql.codegen.schema.Schemas.empty());
    }

    public static MethodNameValidator methodNameValidator(final RepositoriesConfiguration repositories) {
        return new DefaultMethodNameValidator(
                repositories,
                OrchestrationObjectMother.executionErrors(),
                LoggingObjectMother.messages());
    }

    public static MethodResultRowConverterConfigurer methodConverterConfigurer(final ConverterConfiguration converter) {
        return new DefaultMethodResultRowConverterConfigurer(converter, new RecordConverterNames(converter),
                new RecordScanner(FilesConfigurations.defaults(), new JavaSourceParser()));
    }

    public static RepositoryNameConfigurer repositoryNameConfigurer(final RepositoriesConfiguration repositories) {
        return new DefaultRepositoryNameConfigurer(
                LoggingObjectMother.logger(),
                FilesConfigurations.defaults(),
                repositories);
    }

    public static SqlConfigurationParser sqlConfigurationParser() {
        return sqlConfigurationParser(OrchestrationObjectMother.executionErrors());
    }

    public static SqlConfigurationParser sqlConfigurationParser(final ExecutionErrors errors) {
        return new DefaultSqlConfigurationParser(errors);
    }

    public static SqlConfigurationFactory sqlConfigurationFactory(
            final RepositoriesConfiguration repositories,
            final ConverterConfiguration converter) {
        return sqlConfigurationFactory(repositories, converter, OrchestrationObjectMother.executionErrors());
    }

    public static SqlConfigurationFactory sqlConfigurationFactory(
            final RepositoriesConfiguration repositories,
            final ConverterConfiguration converter,
            final ExecutionErrors errors) {
        return new DefaultSqlConfigurationFactory(
                LoggingObjectMother.logger(),
                sqlConfigurationParser(errors),
                methodSettingsConfigurer(repositories),
                methodNameConfigurer(repositories),
                methodNameValidator(repositories),
                methodApiConfigurer(repositories),
                methodParameterConfigurer(),
                methodConverterConfigurer(converter),
                repositoryNameConfigurer(repositories));
    }

    public static SqlStatementParser sqlStatementParser(
            final RepositoriesConfiguration repositories,
            final ConverterConfiguration converter) {
        return new DefaultSqlStatementParser(
                LoggingObjectMother.logger(),
                sqlConfigurationFactory(repositories, converter),
                FilesConfigurations.defaults(),
                OrchestrationObjectMother.executionErrors());
    }

    private FilesObjectMother() {
        // factory class
    }

}
