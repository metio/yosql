/*
 * SPDX-FileCopyrightText: The yosql Authors
 * SPDX-License-Identifier: 0BSD
 */

package wtf.metio.yosql.codegen.orchestration;

import com.palantir.javapoet.TypeSpec;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import wtf.metio.yosql.codegen.logging.LoggingObjectMother;
import wtf.metio.yosql.models.configuration.GeneratedNames;
import wtf.metio.yosql.models.immutables.FilesConfiguration;
import wtf.metio.yosql.models.immutables.PackagedTypeSpec;

import javax.lang.model.element.Modifier;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

/**
 * What a run leaves behind is what it wrote.
 *
 * <p>The output directory survives a build, so a repository whose statement has been deleted or
 * renamed stayed on disk and kept compiling. Nothing could notice: the build was green, and only a
 * fresh checkout would have shown the class was never generated at all.</p>
 */
@DisplayName("output of an earlier run")
class StaleOutputTest {

    @TempDir
    Path output;

    @TempDir
    Path project;

    private DefaultTypeWriter writer() {
        return writer(project.resolve("src/main/yosql"), OrchestrationObjectMother.executionErrors());
    }

    private DefaultTypeWriter writer(final Path input) {
        return writer(input, OrchestrationObjectMother.executionErrors());
    }

    private DefaultTypeWriter writer(final Path input, final ExecutionErrors errors) {
        return new DefaultTypeWriter(
                LoggingObjectMother.logger(),
                FilesConfiguration.builder()
                        .setInputBaseDirectory(input)
                        .setOutputBaseDirectory(output)
                        .build(),
                errors);
    }

    private static PackagedTypeSpec type(final String name) {
        return PackagedTypeSpec.of(TypeSpec.classBuilder(name)
                .addModifiers(Modifier.PUBLIC)
                .addAnnotation(com.palantir.javapoet.AnnotationSpec
                        .builder(com.palantir.javapoet.ClassName.bestGuess("javax.annotation.processing.Generated"))
                        .addMember("value", "$S", GeneratedNames.GENERATOR)
                        .build())
                .build(), "com.example.persistence");
    }

    private Path fileFor(final String name) {
        return output.resolve("com/example/persistence").resolve(name + ".java");
    }

    @Test
    @DisplayName("is removed when this run no longer writes it")
    void removesWhatIsNoLongerGenerated() throws IOException {
        final var first = writer();
        first.writeType(type("TenantRepository"));
        first.writeType(type("AccountRepository"));
        first.removeStaleOutput();
        Assertions.assertTrue(Files.isRegularFile(fileFor("AccountRepository")));

        // The second run stands for a project whose accountRepository statements were deleted.
        final var second = writer();
        second.writeType(type("TenantRepository"));
        second.removeStaleOutput();

        Assertions.assertAll(
                () -> Assertions.assertTrue(Files.isRegularFile(fileFor("TenantRepository")),
                        "what this run wrote stays"),
                () -> Assertions.assertFalse(Files.exists(fileFor("AccountRepository")),
                        "a repository nothing generates any more would otherwise keep compiling"));
    }

    @Test
    @DisplayName("is removed when the same writer runs again and no longer writes it")
    void removesWhatIsNoLongerGeneratedByAReusedWriter() {
        // One writer for both runs, as a YoSQL instance that generates twice holds it.
        final var writer = writer();
        writer.writeType(type("TenantRepository"));
        writer.writeType(type("AccountRepository"));
        writer.removeStaleOutput();

        writer.writeType(type("TenantRepository"));
        writer.removeStaleOutput();

        Assertions.assertAll(
                () -> Assertions.assertTrue(Files.isRegularFile(fileFor("TenantRepository")),
                        "what this run wrote stays"),
                () -> Assertions.assertFalse(Files.exists(fileFor("AccountRepository")),
                        "what only the previous run wrote is not this run's output"));
    }

    @Test
    @DisplayName("is left alone when another configuration wrote it into the same directory")
    void keepsWhatAnotherConfigurationWrote() {
        // Two Maven executions with their own input directories and the default output directory,
        // as the documentation of multiple executions shows them.
        final var reactive = writer(project.resolve("src/main/database/reactive"));
        reactive.writeType(type("ReactiveRepository"));
        reactive.removeStaleOutput();

        final var synchronous = writer(project.resolve("src/main/database/synchronous"));
        synchronous.writeType(type("SynchronousRepository"));
        synchronous.removeStaleOutput();

        Assertions.assertAll(
                () -> Assertions.assertTrue(Files.isRegularFile(fileFor("SynchronousRepository")),
                        "what this run wrote stays"),
                () -> Assertions.assertTrue(Files.isRegularFile(fileFor("ReactiveRepository")),
                        "a repository the other execution generated is not stale output of this one"));
    }

    @Test
    @DisplayName("is still removed when another configuration shares the directory")
    void removesOwnStaleOutputBesideAnotherConfiguration() {
        final var reactiveInput = project.resolve("src/main/database/reactive");
        final var synchronousInput = project.resolve("src/main/database/synchronous");

        final var reactive = writer(reactiveInput);
        reactive.writeType(type("ReactiveRepository"));
        reactive.writeType(type("LegacyRepository"));
        reactive.removeStaleOutput();
        final var synchronous = writer(synchronousInput);
        synchronous.writeType(type("SynchronousRepository"));
        synchronous.removeStaleOutput();

        // The next build of the reactive execution, whose legacy statements were deleted.
        final var again = writer(reactiveInput);
        again.writeType(type("ReactiveRepository"));
        again.removeStaleOutput();

        Assertions.assertAll(
                () -> Assertions.assertTrue(Files.isRegularFile(fileFor("ReactiveRepository"))),
                () -> Assertions.assertTrue(Files.isRegularFile(fileFor("SynchronousRepository")),
                        "the other execution's output is still not this one's to remove"),
                () -> Assertions.assertFalse(Files.exists(fileFor("LegacyRepository")),
                        "what this execution no longer generates is removed all the same"));
    }

    @Test
    @DisplayName("is left alone when somebody replaced it with their own file")
    void keepsAFileThatReplacedGeneratedOutput() throws IOException {
        final var first = writer();
        first.writeType(type("TenantRepository"));
        first.writeType(type("AccountRepository"));
        first.removeStaleOutput();

        Files.writeString(fileFor("AccountRepository"), """
                package com.example.persistence;

                public class AccountRepository {
                }
                """, StandardCharsets.UTF_8);

        final var second = writer();
        second.writeType(type("TenantRepository"));
        second.removeStaleOutput();

        Assertions.assertTrue(Files.isRegularFile(fileFor("AccountRepository")),
                "the record of an earlier run says where a file was, not who wrote what is there now");
    }

    @Test
    @DisplayName("is left alone when it is not ours")
    void keepsWhatSomebodyElseWrote() throws IOException {
        final var handWritten = fileFor("HandWritten");
        Files.createDirectories(handWritten.getParent());
        Files.writeString(handWritten, """
                package com.example.persistence;

                public class HandWritten {
                }
                """, StandardCharsets.UTF_8);

        final var writer = writer();
        writer.writeType(type("TenantRepository"));
        writer.removeStaleOutput();

        Assertions.assertTrue(Files.isRegularFile(handWritten),
                "the output directory is whatever the project pointed it at, and deleting a file "
                        + "somebody wrote there would be far worse than leaving a stale one");
    }

    @Test
    @DisplayName("is left alone when it only mentions the generator's name")
    void keepsAFileThatMerelyNamesUs() throws IOException {
        final var mentioning = fileFor("Mentioning");
        Files.createDirectories(mentioning.getParent());
        Files.writeString(mentioning, """
                package com.example.persistence;

                public class Mentioning {
                    static final String TOOL = "wtf.metio.yosql";
                }
                """, StandardCharsets.UTF_8);

        final var writer = writer();
        writer.writeType(type("TenantRepository"));
        writer.removeStaleOutput();

        Assertions.assertTrue(Files.isRegularFile(mentioning),
                "the name is an ordinary string any file may hold; what marks a file as ours is the "
                        + "@Generated annotation carrying it");
    }

    @Test
    @DisplayName("is still cleaned up when a stranger in the directory is not UTF-8")
    void survivesAFileItCannotDecodeAsUtf8() throws IOException {
        final var latin1 = fileFor("Latin1");
        Files.createDirectories(latin1.getParent());
        // 0xFF is not a valid UTF-8 sequence, so reading it as UTF-8 strictly is an error rather
        // than a replacement character.
        Files.write(latin1, new byte[]{'/', '/', ' ', (byte) 0xFF, '\n'});

        final var first = writer();
        first.writeType(type("TenantRepository"));
        first.writeType(type("AccountRepository"));
        first.removeStaleOutput();

        final var errors = OrchestrationObjectMother.executionErrors();
        final var second = writer(project.resolve("src/main/yosql"), errors);
        second.writeType(type("TenantRepository"));
        second.removeStaleOutput();

        Assertions.assertAll(
                () -> Assertions.assertFalse(errors.hasErrors(),
                        "one file nobody can decode is not a reason to fail a run that has already "
                                + "written its output"),
                () -> Assertions.assertTrue(Files.isRegularFile(latin1), "and not a reason to delete it"),
                () -> Assertions.assertFalse(Files.exists(fileFor("AccountRepository")),
                        "the walk still reaches the stale file behind it"));
    }

}
