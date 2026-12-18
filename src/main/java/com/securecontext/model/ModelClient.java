package com.securecontext.model;

import com.securecontext.data.BusinessTool.Fact;
import java.util.List;

public interface ModelClient {
    record Input(String question, List<Fact> evidence) {
        public Input {
            evidence = List.copyOf(evidence);
        }
    }

    String infer(Input input);
    String label();
}
