package com.ashwin.jsf.idp;

import com.ashwin.jsf.idp.entity.*;
import com.ashwin.jsf.idp.repository.*;
import java.util.List;
import org.hibernate.boot.MetadataSources;
import org.hibernate.boot.registry.StandardServiceRegistryBuilder;
import org.hibernate.engine.spi.SessionFactoryImplementor;
import org.junit.jupiter.api.Test;
import org.springframework.data.jpa.repository.Query;

class PersistenceMappingTest {
    @Test
    void bootMappingsAndCompileRepositoryQueriesWithoutSubstitutingADatabase() {
        var registry = new StandardServiceRegistryBuilder()
                .applySetting("hibernate.dialect", "org.hibernate.dialect.PostgreSQLDialect")
                .applySetting("hibernate.boot.allow_jdbc_metadata_access", false)
                .applySetting("hibernate.hbm2ddl.auto", "none")
                .build();
        try {
            var sources = new MetadataSources(registry);
            List.of(User.class, ClientApplication.class, ClientRedirectUri.class, ClientScope.class,
                    ConsentDecision.class, AuthorizationCode.class, TokenFamily.class,
                    RefreshToken.class, SigningKey.class, AccessToken.class)
                    .forEach(sources::addAnnotatedClass);
            try (var factory = sources.buildMetadata().buildSessionFactory()) {
                var translator = ((SessionFactoryImplementor) factory).getQueryEngine().getHqlTranslator();
                List.of(AuthorizationCodeRepository.class, TokenFamilyRepository.class,
                        RefreshTokenRepository.class, SigningKeyRepository.class).forEach(repository -> {
                            for (var method : repository.getMethods()) {
                                var query = method.getAnnotation(Query.class);
                                if (query != null) {
                                    translator.translate(query.value(), null);
                                }
                            }
                        });
            }
        } finally {
            StandardServiceRegistryBuilder.destroy(registry);
        }
    }
}
