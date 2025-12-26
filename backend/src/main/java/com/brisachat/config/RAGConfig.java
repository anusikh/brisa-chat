package com.brisachat.config;

import dev.langchain4j.data.segment.TextSegment;
import dev.langchain4j.store.embedding.EmbeddingStore;
import dev.langchain4j.store.embedding.pgvector.PgVectorEmbeddingStore;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.enterprise.inject.Produces;
import org.eclipse.microprofile.config.inject.ConfigProperty;

@ApplicationScoped
public class RAGConfig {
    @ConfigProperty(name = "quarkus.datasource.jdbc.url")
    String dbUrl;

    @ConfigProperty(name = "quarkus.datasource.username")
    String dbUsername;

    @ConfigProperty(name = "quarkus.datasource.password")
    String dbPassword;

    @ConfigProperty(name = "rag.documents.path")
    String documentsPath;

    @Produces
    @ApplicationScoped
    public EmbeddingStore<TextSegment> embeddingStore() {
        return PgVectorEmbeddingStore.builder()
                .host(extractHost(dbUrl))
                .port(extractPort(dbUrl))
                .database(extractDatabase(dbUrl))
                .user(dbUsername)
                .password(dbPassword)
                .table("document_embeddings")
                .dimension(1536) // TODO: make dynamic based on model
                .createTable(true)
                .dropTableFirst(false)
                .build();
    }

    private String extractHost(String jdbcUrl) {
        String cleaned = jdbcUrl.replace("jdbc:postgresql://", "");
        return cleaned.split(":")[0];
    }

    private int extractPort(String jdbcUrl) {
        String cleaned = jdbcUrl.replace("jdbc:postgresql://", "");
        String portAndDb = cleaned.split(":")[1];
        return Integer.parseInt(portAndDb.split("/")[0]);
    }

    private String extractDatabase(String jdbcUrl) {
        return jdbcUrl.substring(jdbcUrl.lastIndexOf("/") + 1);
    }

    public String getDocumentsPath() {
        return documentsPath;
    }
}
