package com.just706.blog;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest(properties={
    "spring.datasource.url=jdbc:h2:mem:blog;MODE=PostgreSQL;DB_CLOSE_DELAY=-1",
    "spring.datasource.username=sa", "spring.datasource.password=",
    "blog.local-auth-enabled=true", "blog.local-password=test-password-123456"
})
@ActiveProfiles("local")
@AutoConfigureMockMvc
class ArticleFlowTest {
    @Autowired MockMvc mvc;
    @Autowired ObjectMapper json;
    @Autowired org.springframework.jdbc.core.JdbcTemplate db;
    @Test void invalidQueryReturnsClientError() throws Exception {
        mvc.perform(get("/api/articles").param("size","101"))
            .andExpect(status().isBadRequest()).andExpect(jsonPath("$.error").value("invalid_input"));
    }
    @Test void failedDatabaseWriteKeepsThePublishedSnapshot() throws Exception {
        String old = "{\"slug\":\"rollback-check\",\"title\":\"Old\",\"excerpt\":\"summary\",\"category\":\"notes\",\"tags\":[],\"body\":\"body\",\"version\":0}";
        String created = mvc.perform(post("/api/admin/articles").with(httpBasic("author","test-password-123456")).with(csrf())
            .contentType(MediaType.APPLICATION_JSON).content(old)).andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        long id = json.readTree(created).get("id").asLong();
        mvc.perform(post("/api/admin/articles/{id}/publish",id).with(httpBasic("author","test-password-123456")).with(csrf())
            .contentType(MediaType.APPLICATION_JSON).content("{\"version\":0}")).andExpect(status().isOk());
        mvc.perform(put("/api/admin/articles/{id}",id).with(httpBasic("author","test-password-123456")).with(csrf())
            .contentType(MediaType.APPLICATION_JSON).content(old.replace("\"Old\"","\"Reject\""))).andExpect(status().isOk());
        db.execute("ALTER TABLE article_publication ADD CONSTRAINT publication_test_reject CHECK (title <> 'Reject')");
        try {
            mvc.perform(post("/api/admin/articles/{id}/publish",id).with(httpBasic("author","test-password-123456")).with(csrf())
                .contentType(MediaType.APPLICATION_JSON).content("{\"version\":1}")).andExpect(status().isConflict());
            mvc.perform(get("/api/articles/rollback-check")).andExpect(status().isOk()).andExpect(jsonPath("$.title").value("Old"));
        } finally {
            db.execute("ALTER TABLE article_publication DROP CONSTRAINT publication_test_reject");
        }
    }
    private String input(String title, int version) {
        return "{\"slug\":\"first\",\"title\":\"" + title + "\",\"excerpt\":\"summary\",\"category\":\"notes\",\"tags\":[\"java\"],\"body\":\"Body\",\"version\":" + version + "}";
    }
    @Test void draftsStayPrivateAndPublicationChangesOnlyOnPublish() throws Exception {
        mvc.perform(get("/api/admin/articles")).andExpect(status().isUnauthorized());
        mvc.perform(post("/api/admin/articles").contentType(MediaType.APPLICATION_JSON).content(input("Draft",0)))
            .andExpect(status().isForbidden());
        String created = mvc.perform(post("/api/admin/articles").with(httpBasic("author","test-password-123456")).with(csrf())
            .contentType(MediaType.APPLICATION_JSON).content(input("Draft",0))).andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        JsonNode draft = json.readTree(created);
        long id = draft.get("id").asLong();
        mvc.perform(get("/api/articles/first")).andExpect(status().isNotFound());
        mvc.perform(post("/api/admin/articles/{id}/publish",id).with(httpBasic("author","test-password-123456")).with(csrf())
            .contentType(MediaType.APPLICATION_JSON).content("{\"version\":0}")).andExpect(status().isOk());
        mvc.perform(put("/api/admin/articles/{id}",id).with(httpBasic("author","test-password-123456")).with(csrf())
            .contentType(MediaType.APPLICATION_JSON).content(input("Updated",0))).andExpect(status().isOk());
        mvc.perform(get("/api/articles/first")).andExpect(jsonPath("$.title").value("Draft"));
        mvc.perform(post("/api/admin/articles/{id}/publish",id).with(httpBasic("author","test-password-123456")).with(csrf())
            .contentType(MediaType.APPLICATION_JSON).content("{\"version\":0}")).andExpect(status().isConflict());
        mvc.perform(get("/api/articles/first")).andExpect(jsonPath("$.title").value("Draft"));
        mvc.perform(post("/api/admin/articles/{id}/publish",id).with(httpBasic("author","test-password-123456")).with(csrf())
            .contentType(MediaType.APPLICATION_JSON).content("{\"version\":1}")).andExpect(status().isOk());
        mvc.perform(get("/api/articles/first")).andExpect(jsonPath("$.title").value("Updated"));
        mvc.perform(post("/api/admin/articles/{id}/withdraw",id).with(httpBasic("author","test-password-123456")).with(csrf())
            .contentType(MediaType.APPLICATION_JSON).content("{\"version\":1}")).andExpect(status().isNoContent());
        mvc.perform(get("/api/articles/first")).andExpect(status().isNotFound());
        mvc.perform(get("/api/admin/articles/{id}",id).with(httpBasic("author","test-password-123456")))
            .andExpect(status().isOk()).andExpect(jsonPath("$.title").value("Updated"));
        mvc.perform(post("/api/admin/articles/{id}/archive",id).with(httpBasic("author","test-password-123456")).with(csrf()).contentType(MediaType.APPLICATION_JSON).content("{\"version\":1}"))
            .andExpect(status().isOk()).andExpect(jsonPath("$.archived").value(true)).andExpect(jsonPath("$.version").value(2));
        mvc.perform(post("/api/admin/articles/{id}/publish",id).with(httpBasic("author","test-password-123456")).with(csrf()).contentType(MediaType.APPLICATION_JSON).content("{\"version\":2}")).andExpect(status().isConflict());
        mvc.perform(post("/api/admin/articles/{id}/restore",id).with(httpBasic("author","test-password-123456")).with(csrf()).contentType(MediaType.APPLICATION_JSON).content("{\"version\":1}")).andExpect(status().isConflict());
        mvc.perform(post("/api/admin/articles/{id}/restore",id).with(httpBasic("author","test-password-123456")).with(csrf()).contentType(MediaType.APPLICATION_JSON).content("{\"version\":2}"))
            .andExpect(status().isOk()).andExpect(jsonPath("$.version").value(3));
        mvc.perform(get("/api/articles/first")).andExpect(status().isNotFound());
    }
    @Test void searchAndPaginationOnlyIncludePublishedArticles() throws Exception {
        for (int i = 0; i < 12; i++) {
            String payload = "{\"slug\":\"page-" + i + "\",\"title\":\"Topic " + i
                + "\",\"excerpt\":\"summary\",\"category\":\"notes\",\"tags\":[\"java\"],\"body\":\"body\",\"version\":0}";
            String result = mvc.perform(post("/api/admin/articles").with(httpBasic("author","test-password-123456")).with(csrf())
                .contentType(MediaType.APPLICATION_JSON).content(payload)).andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
            long id = json.readTree(result).get("id").asLong();
            if (i < 11) mvc.perform(post("/api/admin/articles/{id}/publish",id).with(httpBasic("author","test-password-123456")).with(csrf())
                .contentType(MediaType.APPLICATION_JSON).content("{\"version\":0}")).andExpect(status().isOk());
        }
        mvc.perform(get("/api/articles").param("q","topic").param("tag","java").param("page","1").param("size","10"))
            .andExpect(status().isOk()).andExpect(jsonPath("$.total").value(11))
            .andExpect(jsonPath("$.items.length()").value(1));
        mvc.perform(get("/api/articles").param("tag","jav")).andExpect(jsonPath("$.total").value(0));
        mvc.perform(get("/api/articles").param("q","Topic 11")).andExpect(jsonPath("$.total").value(0));
    }
}
