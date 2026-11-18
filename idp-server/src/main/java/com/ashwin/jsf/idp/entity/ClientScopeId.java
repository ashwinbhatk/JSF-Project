package com.ashwin.jsf.idp.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import java.io.Serializable;
import java.util.Objects;

@Embeddable
public class ClientScopeId implements Serializable {
    private static final long serialVersionUID = 1L;

    @Column(name = "client_application_id", nullable = false)
    private Long clientApplicationId;

    @Column(name = "scope", nullable = false, length = 32,
            columnDefinition = "VARCHAR(32) CHARACTER SET ascii COLLATE ascii_bin")
    private String scope;

    protected ClientScopeId() {
    }

    public ClientScopeId(Long clientApplicationId, String scope) {
        this.clientApplicationId = clientApplicationId;
        this.scope = scope;
    }

    public Long getClientApplicationId() {
        return clientApplicationId;
    }

    public String getScope() {
        return scope;
    }

    @Override
    public boolean equals(Object other) {
        if (this == other) {
            return true;
        }
        return other instanceof ClientScopeId that
                && Objects.equals(clientApplicationId, that.clientApplicationId)
                && Objects.equals(scope, that.scope);
    }

    @Override
    public int hashCode() {
        return Objects.hash(clientApplicationId, scope);
    }
}
