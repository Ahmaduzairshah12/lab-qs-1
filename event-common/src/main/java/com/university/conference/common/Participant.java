package com.university.conference.common;

import java.util.Locale;
import java.util.Objects;
import java.util.regex.Pattern;

/**
 * A conference participant. Instances are immutable and validated on creation,
 * so every {@code Participant} in the system is known to be well formed.
 *
 * @param id    unique participant identifier (for example a student or staff number)
 * @param name  display name
 * @param email contact email, stored in lower case
 */
public record Participant(String id, String name, String email) {

    private static final Pattern EMAIL_PATTERN =
            Pattern.compile("^[\\w.+-]+@[\\w-]+(\\.[\\w-]+)+$");

    public Participant {
        id = requireText(id, "id");
        name = requireText(name, "name");
        email = requireText(email, "email").toLowerCase(Locale.ROOT);
        if (!EMAIL_PATTERN.matcher(email).matches()) {
            throw new IllegalArgumentException("Invalid email address: " + email);
        }
    }

    private static String requireText(String value, String field) {
        Objects.requireNonNull(value, () -> "Participant " + field + " must not be null");
        String trimmed = value.trim();
        if (trimmed.isEmpty()) {
            throw new IllegalArgumentException("Participant " + field + " must not be blank");
        }
        return trimmed;
    }
}
