/*
 * SPDX-FileCopyrightText: The yosql Authors
 * SPDX-License-Identifier: 0BSD
 */

package wtf.metio.yosql.codegen.orchestration;

import ch.qos.cal10n.MessageConveyor;
import com.palantir.javapoet.ClassName;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import wtf.metio.yosql.codegen.dao.CodeGenerator;
import wtf.metio.yosql.codegen.files.FileParser;
import wtf.metio.yosql.codegen.logging.LoggingObjectMother;
import wtf.metio.yosql.codegen.records.JavaSourceParser;
import wtf.metio.yosql.codegen.records.RecordScanner;
import wtf.metio.yosql.codegen.schema.SchemaValidator;
import wtf.metio.yosql.codegen.schema.Schemas;
import wtf.metio.yosql.internals.jdk.SupportedLocales;
import wtf.metio.yosql.models.immutables.FilesConfiguration;
import wtf.metio.yosql.models.immutables.PackagedTypeSpec;
import wtf.metio.yosql.models.immutables.SchemaConfiguration;
import wtf.metio.yosql.models.immutables.SqlStatement;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Executor;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * A YoSQL instance may generate more than once, and each run has to answer what a fresh instance
 * would answer for the same inputs.
 */
@DisplayName("a YoSQL instance that runs again")
final class ReusedYoSQLTest {

    @TempDir
    Path sources;

    @Test
    @DisplayName("reads a record edited since its previous run")
    void rereadsEditedRecords() throws IOException {
        writeTenant("String slug");
        final var scanner = new RecordScanner(
                FilesConfiguration.builder().setSourceDirectory(sources).build(),
                new JavaSourceParser());
        final var seen = new ArrayList<List<String>>();
        final FileParser parser = () -> {
            seen.add(scanner.scan(ClassName.get("com.example.domain", "Tenant")).orElseThrow()
                    .components().stream().map(component -> component.name()).toList());
            return List.<SqlStatement>of();
        };
        final var yosql = new DefaultYoSQL(
                parser,
                nothing(),
                (Executor) Runnable::run,
                untimed(),
                new MessageConveyor(SupportedLocales.ENGLISH),
                nowhere(),
                OrchestrationObjectMother.executionErrors(),
                () -> {
                },
                new SchemaValidator(
                        Schemas.empty(),
                        SchemaConfiguration.builder().build(),
                        scanner,
                        LoggingObjectMother.logger()),
                new GeneratedTypeCollisions(scanner),
                scanner);

        yosql.generateCode();
        writeTenant("String slug, String name");
        yosql.generateCode();

        assertEquals(List.of(List.of("slug"), List.of("slug", "name")), seen,
                "the second run has to see the record as it is now, not as the first run read it");
    }

    private void writeTenant(final String components) throws IOException {
        final var directory = Files.createDirectories(sources.resolve("com/example/domain"));
        Files.writeString(directory.resolve("Tenant.java"),
                "package com.example.domain;\n\npublic record Tenant(" + components + ") {\n}\n");
    }

    private static CodeGenerator nothing() {
        return statements -> Stream.<PackagedTypeSpec>empty();
    }

    private static Timer untimed() {
        return new Timer() {
            @Override
            public void timed(final String taskName, final Runnable task) {
                task.run();
            }

            @Override
            public <T> T timed(final String taskName, final java.util.function.Supplier<T> supplier) {
                return supplier.get();
            }

            @Override
            public void printTimings() {
                // nothing was timed
            }
        };
    }

    private static TypeWriter nowhere() {
        return new TypeWriter() {
            @Override
            public void writeType(final PackagedTypeSpec typeSpec) {
                // nothing is generated
            }

            @Override
            public void removeStaleOutput() {
                // nothing was written
            }
        };
    }

}
