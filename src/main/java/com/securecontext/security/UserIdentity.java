package com.securecontext.security;

import java.util.Arrays;
import java.util.Optional;

public enum UserIdentity {
    SALES("sales"), SUPPORT("support"), ADMIN("admin");

    public final String subject;

    UserIdentity(String subject) {
        this.subject = subject;
    }

    public static Optional<UserIdentity> find(String subject) {
        return Arrays.stream(values()).filter(user -> user.subject.equals(subject)).findFirst();
    }
}
