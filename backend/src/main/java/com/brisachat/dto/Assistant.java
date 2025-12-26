package com.brisachat.dto;

import dev.langchain4j.service.SystemMessage;

public interface Assistant {
    @SystemMessage("""
        You are a helpful assistant.
        Answer strictly using the provided context.
        If the answer is not present, say "I don't know".
        
        Also share the link to the exact documentation at the end
        eg: if i have asked about server components,
        it should give a link to /building-your-application/components-details/server-components.md
        """)
    String answer(String question);
}
