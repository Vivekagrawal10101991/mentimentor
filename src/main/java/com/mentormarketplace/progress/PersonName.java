package com.mentormarketplace.progress;

import com.mentormarketplace.user.model.User;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/** A name safe to show to other people: never falls back to a phone number or email. */
public final class PersonName {

    private PersonName() {}

    public static String of(User user, String otherwise) {
        String name = Stream.of(user.getFirstName(), user.getLastName())
                .filter(part -> part != null && !part.isBlank())
                .map(String::strip)
                .collect(Collectors.joining(" "));
        return name.isEmpty() ? otherwise : name;
    }
}
