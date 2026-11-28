package com.lifeos.assistant.domain;

public final class AssistantEnums {
    private AssistantEnums() {}

    public enum MessageRole {
        USER,
        ASSISTANT
    }

    public enum InputMode {
        TEXT,
        VOICE
    }

    public enum AssistantProvider {
        LOCAL_GROUNDED,
        GEMINI,
        OPENAI_COMPATIBLE,
        OLLAMA
    }

    public enum AssistantActionType {
        CREATE_TASK,
        CREATE_REMINDER,
        CREATE_INBOX_ITEM,
        CREATE_KNOWLEDGE_NOTE,
        CREATE_IDEA,
        RECORD_EXPENSE,
        RECORD_INCOME
    }

    public enum AssistantProposalStatus {
        PENDING,
        APPROVED,
        AUTO_EXECUTED,
        REJECTED,
        FAILED
    }
}
