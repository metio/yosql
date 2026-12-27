/*
 * SPDX-FileCopyrightText: The yosql Authors
 * SPDX-License-Identifier: 0BSD
 */
package wtf.metio.yosql.codegen.exceptions;

import java.io.Serial;
import java.nio.file.Path;

/**
 * Signals that the {@code repository:} entry in a statement's front matter cannot be turned into a
 * Java name.
 *
 * <p>YAML accepts any string there, and {@code user-accounts} or {@code com.example.package.Users}
 * read like names until something has to declare them. Refusing them while the file is still in view
 * beats JavaPoet, which rejects the first without naming the file, and the user's compiler, which
 * rejects the second in code nobody wrote.</p>
 */
public final class UnusableDeclaredRepositoryNameException extends RuntimeException {

    @Serial
    private static final long serialVersionUID = 1L;

    private UnusableDeclaredRepositoryNameException(final String message) {
        super(message);
    }

    /**
     * A part of the declared name is not a Java name.
     */
    public static UnusableDeclaredRepositoryNameException inRepository(
            final Path source,
            final String repository,
            final String segment) {
        return new UnusableDeclaredRepositoryNameException(
                ("The front matter of %s names the repository '%s', but '%s' is not usable as a Java name. "
                        + "Write it as Java identifiers separated by dots: 'Users', or in full as "
                        + "'com.example.persistence.UserRepository'.")
                        .formatted(source, repository, segment));
    }

    /**
     * The declared name is usable, but the interface named after it is not.
     */
    public static UnusableDeclaredRepositoryNameException inInterface(
            final Path source,
            final String repository,
            final String interfaceName) {
        return new UnusableDeclaredRepositoryNameException(
                ("The front matter of %s names the repository '%s', and YoSQL generates an interface for it "
                        + "named '%s' by dropping the 'Repository' suffix, which is not usable as a Java name. "
                        + "Choose a repository name whose part before the suffix is a Java identifier.")
                        .formatted(source, repository, interfaceName));
    }

}
