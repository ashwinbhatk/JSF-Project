package com.ashwin.jsf.idp.entity;

import jakarta.persistence.*;
import java.time.Instant;
import java.util.UUID;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

@Entity
@Table(name = "client_scopes")
public class ClientScope {
    @EmbeddedId
    private ClientScopeId id;

    @MapsId("clientApplicationId")
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "client_application_id", nullable = false,
            foreignKey = @ForeignKey(name = "fk_scopes_client"))
    private ClientApplication client;

    protected ClientScope() {
    }

    public ClientScope(ClientApplication client, String scope) {
        this.client = client;
        this.id = new ClientScopeId(client.getId(), scope);
    }

    public ClientScopeId getId() {
        return id;
    }

    public ClientApplication getClient() {
        return client;
    }
}
