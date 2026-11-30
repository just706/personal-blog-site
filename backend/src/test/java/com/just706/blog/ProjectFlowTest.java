package com.just706.blog;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest(properties={"spring.datasource.url=jdbc:h2:mem:projects;MODE=PostgreSQL;DB_CLOSE_DELAY=-1",
    "spring.datasource.username=sa","spring.datasource.password=",
    "blog.local-auth-enabled=true","blog.local-password=test-password-123456"})
@ActiveProfiles("local") @AutoConfigureMockMvc
class ProjectFlowTest {
    @Autowired MockMvc mvc;
    @Autowired ObjectMapper json;
    private String input(String name, int version) {
        return "{\"slug\":\"demo\",\"name\":\""+name+"\",\"subtitle\":\"sub\",\"description\":\"description\",\"status\":\"active\",\"number\":\"01\",\"tags\":[\"Java\"],\"body\":\"body\",\"version\":"+version+"}";
    }
    @Test void draftsStayPrivateAndPublishedSnapshotsUpdateOnlyOnPublish() throws Exception {
        mvc.perform(get("/api/admin/projects")).andExpect(status().isUnauthorized());
        String result = mvc.perform(post("/api/admin/projects").with(httpBasic("author","test-password-123456")).with(csrf())
            .contentType(MediaType.APPLICATION_JSON).content(input("Old",0))).andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        long id = json.readTree(result).get("id").asLong();
        mvc.perform(get("/api/projects/demo")).andExpect(status().isNotFound());
        mvc.perform(post("/api/admin/projects/{id}/publish",id).with(httpBasic("author","test-password-123456")).with(csrf())
            .contentType(MediaType.APPLICATION_JSON).content("{\"version\":0}")).andExpect(status().isOk());
        mvc.perform(put("/api/admin/projects/{id}",id).with(httpBasic("author","test-password-123456")).with(csrf())
            .contentType(MediaType.APPLICATION_JSON).content(input("New",0))).andExpect(status().isOk());
        mvc.perform(get("/api/projects/demo")).andExpect(jsonPath("$.name").value("Old"));
        mvc.perform(post("/api/admin/projects/{id}/publish",id).with(httpBasic("author","test-password-123456")).with(csrf())
            .contentType(MediaType.APPLICATION_JSON).content("{\"version\":0}")).andExpect(status().isConflict());
        mvc.perform(post("/api/admin/projects/{id}/publish",id).with(httpBasic("author","test-password-123456")).with(csrf())
            .contentType(MediaType.APPLICATION_JSON).content("{\"version\":1}")).andExpect(status().isOk());
        mvc.perform(get("/api/projects/demo")).andExpect(jsonPath("$.name").value("New"));
        mvc.perform(post("/api/admin/projects/{id}/archive",id).with(httpBasic("author","test-password-123456")).with(csrf())
            .contentType(MediaType.APPLICATION_JSON).content("{\"version\":1}")).andExpect(status().isOk()).andExpect(jsonPath("$.archived").value(true));
        mvc.perform(get("/api/projects/demo")).andExpect(status().isNotFound());
        mvc.perform(post("/api/admin/projects/{id}/restore",id).with(httpBasic("author","test-password-123456")).with(csrf())
            .contentType(MediaType.APPLICATION_JSON).content("{\"version\":2}")).andExpect(status().isOk());
        mvc.perform(get("/api/projects/demo")).andExpect(status().isNotFound());
    }
}
