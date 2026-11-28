package com.lifeos.integrations.domain;

public final class IntegrationEnums {
    private IntegrationEnums() {}

    public enum IntegrationProvider {
        GOOGLE,
        GITHUB
    }

    public enum ConnectionStatus {
        DISCONNECTED,
        CONNECTED,
        EXPIRED,
        REVOKED,
        ERROR
    }

    public enum ProposalStatus {
        PENDING,
        EXECUTED,
        REJECTED,
        FAILED
    }

    public enum IntegrationActionType {
        CREATE_CALENDAR_EVENT,
        CREATE_GMAIL_DRAFT,
        BACKUP_TO_DRIVE,
        CREATE_GITHUB_ISSUE
    }
}
