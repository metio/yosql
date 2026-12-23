/*
 * SPDX-FileCopyrightText: The yosql Authors
 * SPDX-License-Identifier: 0BSD
 */
package wtf.metio.yosql.codegen.orchestration;

import com.palantir.javapoet.ClassName;
import com.palantir.javapoet.TypeSpec;
import wtf.metio.yosql.codegen.exceptions.DuplicateGeneratedTypeException;
import wtf.metio.yosql.codegen.exceptions.GeneratedTypeExistsException;
import wtf.metio.yosql.codegen.records.RecordScanner;
import wtf.metio.yosql.models.immutables.PackagedTypeSpec;

import java.nio.file.Files;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;

/**
 * Two types that would end up as one file.
 *
 * <p>Every generated type is one file, named after itself, and the names that can meet are settled
 * by rules that never see each other: a repository interface is the repository's name without its
 * suffix, a generated record is whatever {@code resultRowType} says, a converter is a prefix and a
 * suffix around a record's name — and a class somebody wrote by hand is subject to no rule at all.
 * Nothing about any one of those names is wrong on its own, which is why no generator can catch
 * this and why it is caught here, where the whole set exists at once and nothing is on disk yet.</p>
 *
 * <p>Both directions matter. Two generated types agreeing is one file written twice, whichever runs
 * second surviving. A generated type agreeing with a file the project already has is two files
 * claiming one name, which {@code javac} reports as a duplicate class in whichever of them it
 * reaches first — pointing at neither the statement nor the setting that chose the name.</p>
 */
public final class GeneratedTypeCollisions {

    private final RecordScanner scanner;

    public GeneratedTypeCollisions(final RecordScanner scanner) {
        this.scanner = scanner;
    }

    public void reject(final List<PackagedTypeSpec> generated) {
        rejectAgainstEachOther(generated);
        rejectAgainstExistingSources(generated);
    }

    private static void rejectAgainstEachOther(final List<PackagedTypeSpec> generated) {
        final var byName = new LinkedHashMap<String, List<PackagedTypeSpec>>();
        generated.forEach(spec -> byName.computeIfAbsent(nameOf(spec), key -> new ArrayList<>()).add(spec));
        for (final var entry : byName.entrySet()) {
            if (entry.getValue().size() > 1) {
                throw new DuplicateGeneratedTypeException(entry.getKey(), entry.getValue().stream()
                        .map(spec -> describe(spec.getType().kind()))
                        .toList());
            }
        }
    }

    /**
     * A {@code sourceDirectory} may legitimately hold YoSQL's output of an earlier run, which is the
     * file this run is about to replace rather than a collision. Only a file carrying the generator's
     * {@code @Generated} annotation counts as such; any other file of that name fails the build.
     */
    private void rejectAgainstExistingSources(final List<PackagedTypeSpec> generated) {
        for (final var spec : generated) {
            final var existing = scanner.locationOf(ClassName.bestGuess(nameOf(spec)));
            if (Files.isRegularFile(existing) && !GeneratedFiles.writtenByUs(existing)) {
                throw new GeneratedTypeExistsException(nameOf(spec),
                        describe(spec.getType().kind()), existing);
            }
        }
    }

    private static String nameOf(final PackagedTypeSpec spec) {
        return spec.getPackageName() + "." + spec.getType().name();
    }

    /**
     * JavaPoet spells its kinds in capitals, which reads as shouting in the middle of a sentence.
     */
    private static String describe(final TypeSpec.Kind kind) {
        return switch (kind) {
            case INTERFACE -> "an interface";
            case RECORD -> "a record";
            case ENUM -> "an enum";
            case ANNOTATION -> "an annotation";
            case CLASS -> "a class";
        };
    }

}
