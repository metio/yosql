/*
 * SPDX-FileCopyrightText: The yosql Authors
 * SPDX-License-Identifier: 0BSD
 */
package wtf.metio.yosql.codegen.exceptions;

import java.io.Serial;
import java.nio.file.Path;

/**
 * Signals that the {@code repository:} entry in a statement's front matter cannot be read as a class
 * and the packages it sits in.
 *
 * <p>YAML accepts any string there, and {@code user-accounts}, {@code com.example.users} or
 * {@code com.example.package.Users} read like names until something has to declare them. Refusing
 * them while the file is still in view beats JavaPoet, which rejects the first two without naming
 * the file, and the user's compiler, which rejects the third in code nobody wrote.</p>
 */
public final class UnusableDeclaredRepositoryNameException extends RuntimeException {

    @Serial
    private static final long serialVersionUID = 1L;

    public UnusableDeclaredRepositoryNameException(final Path source, final String repository, final String part) {
        super(("The front matter of %s names the repository '%s', but YoSQL cannot use '%s' in it. Write a "
                + "class name that starts with an uppercase letter, such as 'Users', or put packages that "
                + "start with a lowercase letter in front of it, as in "
                + "'com.example.persistence.UserRepository'. No part can be a Java keyword.")
                .formatted(source, repository, part));
    }

}
