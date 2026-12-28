/*
 * SPDX-FileCopyrightText: The yosql Authors
 * SPDX-License-Identifier: 0BSD
 */

package wtf.metio.yosql.codegen.dao;

import com.palantir.javapoet.JavaFile;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;
import wtf.metio.yosql.codegen.files.FilesObjectMother;
import wtf.metio.yosql.internals.testing.configs.LoggingConfigurations;
import wtf.metio.yosql.internals.testing.configs.RepositoriesConfigurations;
import wtf.metio.yosql.internals.testing.configs.SqlConfigurations;
import wtf.metio.yosql.models.configuration.ReturningMode;
import wtf.metio.yosql.models.configuration.SqlParameter;
import wtf.metio.yosql.models.configuration.SqlStatementType;
import wtf.metio.yosql.models.immutables.LoggingConfiguration;
import wtf.metio.yosql.models.immutables.PackagedTypeSpec;
import wtf.metio.yosql.models.immutables.RepositoriesConfiguration;
import wtf.metio.yosql.models.immutables.SqlConfiguration;
import wtf.metio.yosql.models.immutables.SqlStatement;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;

/**
 * The repositories YoSQL writes are Java.
 *
 * <p>Every other test in this package compares generated code against a string, and that string was
 * copied from the generator's own output — so a generator that emits a method missing its closing
 * brace produces an expectation missing it too, and the suite agrees with itself forever. Four
 * returning modes shipped that way, and neither the snapshots nor the example projects could see it:
 * the examples only generate the combinations they happen to use.</p>
 *
 * <p>This asks javac instead. It has no opinion that can be blessed by re-recording, it reads the
 * whole file rather than the one method under test, and it covers combinations no example project
 * has a reason to contain.</p>
 */
@DisplayName("a generated repository")
class GeneratedRepositoryCompilesTest {

    private static final String REPOSITORY = "com.example.persistence.DataRepository";

    /**
     * The converter every generated repository calls, and the only type it needs that is neither in
     * the JDK nor generated beside it. Compiled with the repository rather than put on the class
     * path, so that the test says what shape the generated code expects of it.
     */
    private static final JavaCompilation.Source CONVERTER = new JavaCompilation.Source(
            "com.example.persistence.converter.ToMapConverter",
            """
            package com.example.persistence.converter;

            public final class ToMapConverter {
                public java.util.Map<java.lang.String, java.lang.Object> apply(
                        final java.sql.ResultSet resultSet) throws java.sql.SQLException {
                    return java.util.Map.of();
                }
            }
            """);

    static Stream<Arguments> configurations() {
        final var arguments = new ArrayList<Arguments>();
        for (final var type : SqlStatementType.values()) {
            for (final var returningMode : ReturningMode.values()) {
                for (final var logging : loggingApis()) {
                    for (final var createConnection : List.of(true, false)) {
                        for (final var catchAndRethrow : List.of(true, false)) {
                            arguments.add(Arguments.of(
                                    "%s %s logging=%s connection=%s catch=%s".formatted(type, returningMode,
                                            logging.api(), createConnection, catchAndRethrow),
                                    SqlConfiguration.copyOf(SqlConfigurations.sqlConfiguration())
                                            .withType(type)
                                            .withReturningMode(returningMode)
                                            .withUsePreparedStatement(true)
                                            .withCreateConnection(createConnection)
                                            .withCatchAndRethrow(catchAndRethrow),
                                    logging));
                        }
                    }
                }
            }
        }
        return arguments.stream();
    }

    private static List<LoggingConfiguration> loggingApis() {
        final var apis = new ArrayList<LoggingConfiguration>();
        apis.add(LoggingConfigurations.defaults());
        apis.addAll(LoggingConfigurations.all());
        return apis;
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("configurations")
    @DisplayName("compiles")
    void compiles(
            final String description,
            final SqlConfiguration configuration,
            final LoggingConfiguration logging) {
        final var errors = JavaCompilation.errorsIn(List.of(CONVERTER, repository(configuration, logging)));
        Assertions.assertTrue(errors.isEmpty(),
                () -> "javac rejected the repository generated for " + description + ":\n"
                        + String.join("\n", errors) + "\n\n"
                        + repository(configuration, logging).code());
    }

    /**
     * The statement shapes that take a different path through the generator than a plain one: a
     * collection parameter assembles its query from parts rather than reading one constant, a batch
     * binds arrays, and an unprepared statement carries its query as text.
     */
    static Stream<Arguments> shapes() {
        final var plain = SqlConfiguration.copyOf(SqlConfigurations.sqlConfiguration());
        final var iterable = SqlParameter.builder()
                .setName("ids")
                .setType("java.lang.Iterable<java.lang.Long>")
                .setIndices(new int[]{1})
                .build();
        final var shapes = List.of(
                Arguments.of("collection parameter",
                        plain.withParameters(SqlConfigurations.collectionParameter()),
                        "SELECT raw FROM table WHERE name in (:names);"),
                Arguments.of("iterable collection parameter",
                        plain.withParameters(iterable),
                        "SELECT raw FROM table WHERE id in (:ids);"),
                Arguments.of("negated iterable collection parameter",
                        plain.withParameters(iterable),
                        "SELECT raw FROM table WHERE id not in ('x', :ids);"),
                Arguments.of("batch",
                        plain.withExecuteBatch(true)
                                .withType(SqlStatementType.WRITING).withReturningMode(ReturningMode.NONE),
                        "SELECT raw FROM table WHERE test = ? AND id = ?;"),
                Arguments.of("batch with three parameters",
                        plain.withExecuteBatch(true)
                                .withType(SqlStatementType.WRITING).withReturningMode(ReturningMode.NONE)
                                .withParameters(SqlConfigurations.testParameter(),
                                        SqlConfigurations.idParameter(), SqlConfigurations.idOtherParameter()),
                        "SELECT raw FROM table WHERE test = ? AND id = ? AND idOther = ?;"),
                Arguments.of("unprepared statement without parameters",
                        plain.withParameters(List.of()).withUsePreparedStatement(false)
                                .withType(SqlStatementType.WRITING).withReturningMode(ReturningMode.NONE),
                        "DELETE FROM table;"),
                Arguments.of("statement holding a regular expression",
                        plain.withParameters(List.of()),
                        "SELECT raw FROM table WHERE digits ~ '\\d+' AND label = 'a''b';"));
        final var arguments = new ArrayList<Arguments>();
        for (final var shape : shapes) {
            for (final var logging : loggingApis()) {
                arguments.add(Arguments.of(shape.get()[0] + " logging=" + logging.api(),
                        shape.get()[1], shape.get()[2], logging));
            }
        }
        return arguments.stream();
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("shapes")
    @DisplayName("compiles whatever shape the statement takes")
    void compilesEveryShape(
            final String description,
            final SqlConfiguration configuration,
            final String rawStatement,
            final LoggingConfiguration logging) {
        final var source = repository(configuration, logging, rawStatement);
        // Only a writing statement gets a batch method, and a repository without one compiles just as well.
        if (configuration.executeBatch().orElse(Boolean.FALSE)) {
            Assertions.assertTrue(source.code().contains("int[] queryDataBatch("),
                    () -> "no batch method was generated for " + description + ":\n" + source.code());
        }
        final var errors = JavaCompilation.errorsIn(List.of(CONVERTER, source));
        Assertions.assertTrue(errors.isEmpty(),
                () -> "javac rejected the repository generated for " + description + ":\n"
                        + String.join("\n", errors) + "\n\n" + source.code());
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("configurations")
    @DisplayName("declares an interface the repository itself satisfies")
    void interfaceMatchesImplementation(
            final String description,
            final SqlConfiguration configuration,
            final LoggingConfiguration logging) {
        final var repositories = RepositoriesConfigurations.defaults();
        final var generator = DaoObjectMother.repositoryGenerator(logging, repositories);
        final var statements = statements(SqlConfiguration.copyOf(configuration)
                .withRepositoryInterface(REPOSITORY + "Interface"));
        final var declaration = generator.generateRepositoryInterface(REPOSITORY + "Interface", statements);
        final var errors = JavaCompilation.errorsIn(List.of(CONVERTER,
                new JavaCompilation.Source(REPOSITORY + "Interface", asSource(declaration))));
        Assertions.assertTrue(errors.isEmpty(),
                () -> "javac rejected the interface generated for " + description + ":\n"
                        + String.join("\n", errors) + "\n\n" + asSource(declaration));
    }

    static Stream<LoggingConfiguration> loggingConfigurations() {
        return loggingApis().stream();
    }

    /**
     * A vendor may hold characters a Java name cannot, such as the slash of {@code DB2/LINUXX8664}.
     * The constant is named after a sanitised vendor while the switch picking it still matches what
     * the driver reports.
     */
    @ParameterizedTest(name = "logging={0}")
    @MethodSource("loggingConfigurations")
    @DisplayName("compiles when a vendor holds characters a Java name cannot")
    void compilesVendorsWithAnyCharacters(final LoggingConfiguration logging) {
        final var base = SqlConfiguration.copyOf(SqlConfigurations.sqlConfiguration());
        final var generated = DaoObjectMother
                .repositoryGenerator(logging, RepositoriesConfigurations.defaults())
                .generateRepositoryClass(REPOSITORY, statements(List.of(
                        base.withVendor("DB2/LINUXX8664"),
                        base.withVendor("PostgreSQL"),
                        base)));
        final var source = new JavaCompilation.Source(REPOSITORY, asSource(generated));
        final var errors = JavaCompilation.errorsIn(List.of(CONVERTER, source));
        Assertions.assertAll(
                () -> Assertions.assertTrue(errors.isEmpty(),
                        () -> "javac rejected the repository:\n" + String.join("\n", errors) + "\n\n" + source.code()),
                () -> Assertions.assertTrue(source.code().contains("case \"DB2/LINUXX8664\":"), source::code));
    }

    /**
     * The field holding the DataSource, the constructor parameter filling it and the methods using
     * it come from different generators, which only javac sees together.
     */
    static Stream<Arguments> overloadSettings() {
        final var base = SqlConfiguration.copyOf(SqlConfigurations.sqlConfiguration());
        final var optedIn = base.withCreateConnection(false).withGenerateConnectionOverloads(true);
        final var optedOut = base.withCreateConnection(false).withGenerateConnectionOverloads(false);
        final var arguments = new ArrayList<Arguments>();
        for (final var logging : loggingApis()) {
            arguments.add(Arguments.of("one statement opts in logging=" + logging.api(),
                    RepositoriesConfigurations.withoutConnectionOverloads(),
                    List.of(optedIn), logging));
            arguments.add(Arguments.of("one of two statements opts out logging=" + logging.api(),
                    RepositoriesConfigurations.defaults(),
                    List.of(optedOut, base.withName("queryOther")), logging));
            arguments.add(Arguments.of("every statement opts out logging=" + logging.api(),
                    RepositoriesConfigurations.defaults(),
                    List.of(optedOut, optedOut.withName("queryOther")), logging));
        }
        return arguments.stream();
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("overloadSettings")
    @DisplayName("compiles a repository mixing overload settings")
    void compilesMixedOverloadSettings(
            final String description,
            final RepositoriesConfiguration repositories,
            final List<SqlConfiguration> configurations,
            final LoggingConfiguration logging) {
        final var source = repository(repositories, configurations, logging);
        final var errors = JavaCompilation.errorsIn(List.of(CONVERTER, source));
        Assertions.assertTrue(errors.isEmpty(),
                () -> "javac rejected the repository generated for " + description + ":\n"
                        + String.join("\n", errors) + "\n\n" + source.code());
    }

    /**
     * The generators read the repository name back into a package and a class, so a name the
     * configurer accepts has to survive that as well as compile.
     */
    @ParameterizedTest(name = "{0}")
    @ValueSource(strings = {
            "Users", "Outer$Inner", "Repository", "Ünïcode", "var.Users", "com.example.persistence.YourRepository"})
    @DisplayName("is declared under the name its front matter gives it")
    void compilesUnderDeclaredName(final String declared) {
        final var repositories = RepositoriesConfiguration.copyOf(RepositoriesConfigurations.defaults())
                .withGenerateInterfaces(true);
        final var configuration = FilesObjectMother.repositoryNameConfigurer(repositories).configureNames(
                SqlConfiguration.copyOf(SqlConfigurations.sqlConfiguration()).withRepository(declared),
                Path.of("src", "main", "yosql", "queryData.sql"));
        final var className = configuration.repository().orElseThrow();
        final var interfaceName = configuration.repositoryInterface().orElseThrow();
        final var generator = DaoObjectMother.repositoryGenerator(LoggingConfigurations.defaults(), repositories);
        final var repository = generator.generateRepositoryClass(className, statements(configuration));
        final var declaration = generator.generateRepositoryInterface(interfaceName, statements(configuration));
        final var errors = JavaCompilation.errorsIn(List.of(CONVERTER,
                new JavaCompilation.Source(className, asSource(repository)),
                new JavaCompilation.Source(interfaceName, asSource(declaration))));
        Assertions.assertAll(
                () -> Assertions.assertEquals(className, qualifiedName(repository)),
                () -> Assertions.assertEquals(interfaceName, qualifiedName(declaration)),
                () -> Assertions.assertTrue(errors.isEmpty(),
                        () -> "javac rejected the repository generated for " + declared + ":\n"
                                + String.join("\n", errors) + "\n\n" + asSource(repository)));
    }

    private static String qualifiedName(final PackagedTypeSpec generated) {
        return generated.getPackageName() + "." + generated.getType().name();
    }

    private static JavaCompilation.Source repository(
            final RepositoriesConfiguration repositories,
            final List<SqlConfiguration> configurations,
            final LoggingConfiguration logging) {
        final var generated = DaoObjectMother
                .repositoryGenerator(logging, repositories)
                .generateRepositoryClass(REPOSITORY, statements(configurations));
        return new JavaCompilation.Source(REPOSITORY, asSource(generated));
    }

    private static List<SqlStatement> statements(final List<SqlConfiguration> configurations) {
        return configurations.stream()
                .<SqlStatement>map(configuration -> SqlStatement.builder()
                        .setSourcePath(Path.of("src", "main", "yosql", "queryData.sql"))
                        .setConfiguration(configuration)
                        .setRawStatement("SELECT raw FROM table WHERE test = ? AND id = ?;")
                        .build())
                .toList();
    }

    private static JavaCompilation.Source repository(
            final SqlConfiguration configuration,
            final LoggingConfiguration logging) {
        return repository(configuration, logging, "SELECT raw FROM table WHERE test = ? AND id = ?;");
    }

    private static JavaCompilation.Source repository(
            final SqlConfiguration configuration,
            final LoggingConfiguration logging,
            final String rawStatement) {
        final var generated = DaoObjectMother
                .repositoryGenerator(logging, RepositoriesConfigurations.defaults())
                .generateRepositoryClass(REPOSITORY, statements(configuration, rawStatement));
        return new JavaCompilation.Source(REPOSITORY, asSource(generated));
    }

    private static String asSource(final PackagedTypeSpec generated) {
        return JavaFile.builder(generated.getPackageName(), generated.getType()).build().toString();
    }

    private static List<SqlStatement> statements(final SqlConfiguration configuration) {
        return statements(configuration, "SELECT raw FROM table WHERE test = ? AND id = ?;");
    }

    private static List<SqlStatement> statements(
            final SqlConfiguration configuration,
            final String rawStatement) {
        return List.of(SqlStatement.builder()
                .setSourcePath(Path.of("src", "main", "yosql", "queryData.sql"))
                .setConfiguration(configuration)
                .setRawStatement(rawStatement)
                .build());
    }

}
