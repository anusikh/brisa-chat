package com.brisachat;

import com.brisachat.config.RAGConfig;
import com.brisachat.dto.Assistant;
import dev.langchain4j.data.document.Document;
import dev.langchain4j.data.document.DocumentSplitter;
import dev.langchain4j.data.document.Metadata;
import dev.langchain4j.data.document.splitter.DocumentSplitters;
import dev.langchain4j.data.embedding.Embedding;
import dev.langchain4j.data.segment.TextSegment;
import dev.langchain4j.model.chat.ChatModel;
import dev.langchain4j.model.embedding.EmbeddingModel;
import dev.langchain4j.rag.content.retriever.ContentRetriever;
import dev.langchain4j.rag.content.retriever.EmbeddingStoreContentRetriever;
import dev.langchain4j.service.AiServices;
import dev.langchain4j.store.embedding.EmbeddingStore;
import io.quarkus.runtime.StartupEvent;
import io.vertx.core.json.JsonObject;
import jakarta.enterprise.event.Observes;
import jakarta.inject.Inject;
import jakarta.ws.rs.Consumes;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.POST;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;

@Path("/chat")
@Consumes(MediaType.APPLICATION_JSON)
@Produces(MediaType.APPLICATION_JSON)
public class ChatResource {

    @Inject
    EmbeddingModel embeddingModel;

    @Inject
    ChatModel chatLanguageModel;

    @Inject
    EmbeddingStore<TextSegment> embeddingStore;

    @Inject
    RAGConfig ragConfig;

    Assistant ass;

    void onStart(@Observes StartupEvent ev) {
        try {
            ass = buildAssistant();
        } catch (Exception e) {
            throw new RuntimeException("Failed to index documents", e);
        }
    }

    @POST
    public Response chat(JsonObject chatRequest) {
        try {
            String answer = ass.answer(chatRequest.getString("question"));
            return Response.ok().entity(answer).build();
        } catch (Exception e) {
            return Response.serverError().entity(e.getMessage()).build();
        }
    }

    @GET
    @Path("/index")
    public Response index() {
        try {
            // TODO: can probably introduce some notification system to know when indexing has ended
            indexAllDocuments();
            return Response.ok().build();
        } catch (Exception e) {
            return Response.serverError().entity(e.getMessage()).build();
        }
    }

    private void indexAllDocuments() throws IOException {
        String docPath = ragConfig.getDocumentsPath();
        java.nio.file.Path rootPath = Paths.get(ragConfig.getDocumentsPath());

        if (!Files.exists(rootPath)) {
            throw new IOException("Documents path does not exist: " + docPath);
        }

        List<Document> documents = loadMarkdownDocuments(rootPath);

        // TODO: use values from config
        DocumentSplitter splitter = DocumentSplitters.recursive(
                1000,
                200
        );

        for (Document document : documents) {
            List<TextSegment> segments = splitter.split(document);

            // Embed and store in batches
            for (TextSegment segment : segments) {
                Embedding embedding = embeddingModel.embed(segment).content();
                embeddingStore.add(embedding, segment);
            }

        }
    }

    private Assistant buildAssistant() {
        ContentRetriever retriever =
                EmbeddingStoreContentRetriever.builder()
                        .embeddingStore(embeddingStore)
                        .embeddingModel(embeddingModel)
                        .maxResults(5)
                        .build();
        return AiServices.builder(Assistant.class)
                .chatModel(chatLanguageModel)
                .contentRetriever(retriever)
                .build();
    }


    private List<Document> loadMarkdownDocuments(java.nio.file.Path rootPath) throws IOException {
        List<Document> documents = new ArrayList<>();

        try (Stream<java.nio.file.Path> paths = Files.walk(rootPath)) {
            paths.filter(Files::isRegularFile)
                    .filter(path -> path.toString().endsWith(".md"))
                    .forEach(path -> {
                        try {
                            String content = Files.readString(path);
                            String relativePath = rootPath.relativize(path).toString();

                            Metadata metadata = new Metadata();
                            metadata.put("file_path", relativePath);
                            metadata.put("file_name", path.getFileName().toString());
                            metadata.put("full_path", path.toString());

                            Document document = Document.from(content, metadata);

                            documents.add(document);
                        } catch (IOException e) {
                            System.out.println("something went wrong reading file: " + path.toString());
                        }
                    });
        }


        return documents;
    }


}
