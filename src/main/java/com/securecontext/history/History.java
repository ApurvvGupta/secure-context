package com.securecontext.history;

import com.securecontext.security.UserIdentity;
import java.util.List;

public interface History {
    record Turn(String question, String answer) {}
    void save(UserIdentity user, Turn turn);
    List<Turn> recent(UserIdentity user);
}
