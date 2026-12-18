package com.securecontext.data;

import com.securecontext.security.UserIdentity;
import java.util.List;

public interface BusinessTool {
    record Fact(String title, String content) {}
    List<Fact> search(UserIdentity user, String question);
}
