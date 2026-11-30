package com.just706.blog;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import javax.imageio.ImageIO;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest(properties={"spring.datasource.url=jdbc:h2:mem:media;MODE=PostgreSQL;DB_CLOSE_DELAY=-1",
 "spring.datasource.username=sa","spring.datasource.password=",
 "blog.local-auth-enabled=true","blog.local-password=test-password-123456",
 "blog.media-directory=${java.io.tmpdir}/just706-media-test"})
@ActiveProfiles("local") @AutoConfigureMockMvc
class MediaFlowTest {
 @Autowired MockMvc mvc;
 @Autowired ObjectMapper json;
 @Test void draftImageIsPrivateUntilPublicationAndBecomesPrivateAfterWithdrawal() throws Exception {
   ByteArrayOutputStream bytes=new ByteArrayOutputStream();
   ImageIO.write(new BufferedImage(2,2,BufferedImage.TYPE_INT_RGB),"png",bytes);
   MockMultipartFile image=new MockMultipartFile("file","test.png","image/png",bytes.toByteArray());
   mvc.perform(multipart("/api/admin/media").file(image).with(csrf())).andExpect(status().isUnauthorized());
   String uploaded=mvc.perform(multipart("/api/admin/media").file(image).with(httpBasic("author","test-password-123456")).with(csrf()))
      .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
   String url=json.readTree(uploaded).get("url").asText();
   mvc.perform(get(url)).andExpect(status().isNotFound());
   mvc.perform(get(url.replace("/api/media/","/api/admin/media/"))).andExpect(status().isUnauthorized());
   mvc.perform(get(url.replace("/api/media/","/api/admin/media/")).with(httpBasic("author","test-password-123456"))).andExpect(status().isOk());
   String draft=json.writeValueAsString(java.util.Map.of("slug","media-test","title","image","excerpt","summary","category","notes","tags",java.util.List.of(),"body","![example]("+url+")","version",0));
   String created=mvc.perform(post("/api/admin/articles").with(httpBasic("author","test-password-123456")).with(csrf())
      .contentType(MediaType.APPLICATION_JSON).content(draft)).andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
   long id=json.readTree(created).get("id").asLong();
   mvc.perform(delete("/api/admin/media/{id}",json.readTree(uploaded).get("id").asText()).with(httpBasic("author","test-password-123456")).with(csrf())).andExpect(status().isConflict());
   mvc.perform(post("/api/admin/articles/{id}/publish",id).with(httpBasic("author","test-password-123456")).with(csrf())
      .contentType(MediaType.APPLICATION_JSON).content("{\"version\":0}")).andExpect(status().isOk());
   mvc.perform(get(url)).andExpect(status().isOk()).andExpect(content().contentType("image/png"));
   String project=json.writeValueAsString(java.util.Map.of("slug","media-project","name","project","subtitle","subtitle","description","summary","status","active","number","01","tags",java.util.List.of(),"body","![example]("+url+")","version",0));
   String made=mvc.perform(post("/api/admin/projects").with(httpBasic("author","test-password-123456")).with(csrf())
      .contentType(MediaType.APPLICATION_JSON).content(project)).andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
   long projectId=json.readTree(made).get("id").asLong();
   mvc.perform(post("/api/admin/projects/{id}/publish",projectId).with(httpBasic("author","test-password-123456")).with(csrf())
      .contentType(MediaType.APPLICATION_JSON).content("{\"version\":0}")).andExpect(status().isOk());
   mvc.perform(post("/api/admin/articles/{id}/withdraw",id).with(httpBasic("author","test-password-123456")).with(csrf())
      .contentType(MediaType.APPLICATION_JSON).content("{\"version\":0}")).andExpect(status().isNoContent());
   mvc.perform(get(url)).andExpect(status().isOk());
   mvc.perform(post("/api/admin/projects/{id}/withdraw",projectId).with(httpBasic("author","test-password-123456")).with(csrf())
      .contentType(MediaType.APPLICATION_JSON).content("{\"version\":0}")).andExpect(status().isNoContent());
   mvc.perform(get(url)).andExpect(status().isNotFound());
 }
 @Test void invalidImageCannotBeUploaded() throws Exception {
   MockMultipartFile file=new MockMultipartFile("file","fake.png","image/png","not an image".getBytes());
   mvc.perform(multipart("/api/admin/media").file(file).with(httpBasic("author","test-password-123456")).with(csrf()))
      .andExpect(status().isBadRequest());
 }
 @Test void missingFileCannotBeRestored() throws Exception {
   ByteArrayOutputStream bytes=new ByteArrayOutputStream();
   ImageIO.write(new BufferedImage(2,2,BufferedImage.TYPE_INT_RGB),"png",bytes);
   String uploaded=mvc.perform(multipart("/api/admin/media").file(new MockMultipartFile("file","lost.png","image/png",bytes.toByteArray())).with(httpBasic("author","test-password-123456")).with(csrf()))
      .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
   String id=json.readTree(uploaded).get("id").asText();
   mvc.perform(delete("/api/admin/media/{id}",id).with(httpBasic("author","test-password-123456")).with(csrf())).andExpect(status().isNoContent());
   java.nio.file.Files.delete(java.nio.file.Path.of(System.getProperty("java.io.tmpdir"),"just706-media-test",id));
   mvc.perform(post("/api/admin/media/{id}/restore",id).with(httpBasic("author","test-password-123456")).with(csrf())).andExpect(status().isConflict());
   mvc.perform(get("/api/admin/media/{id}",id).with(httpBasic("author","test-password-123456"))).andExpect(status().isNotFound());
 }
 @Test void unusedImageCanBeRemovedAndCannotBeReferencedLater() throws Exception {
   ByteArrayOutputStream bytes=new ByteArrayOutputStream();
   ImageIO.write(new BufferedImage(2,2,BufferedImage.TYPE_INT_RGB),"png",bytes);
   String uploaded=mvc.perform(multipart("/api/admin/media").file(new MockMultipartFile("file","test.png","image/png",bytes.toByteArray())).with(httpBasic("author","test-password-123456")).with(csrf()))
      .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
   String id=json.readTree(uploaded).get("id").asText();
   mvc.perform(delete("/api/admin/media/{id}",id).with(csrf())).andExpect(status().isUnauthorized());
   mvc.perform(delete("/api/admin/media/{id}",id).with(httpBasic("author","test-password-123456")).with(csrf())).andExpect(status().isNoContent());
   mvc.perform(get("/api/admin/media/{id}",id).with(httpBasic("author","test-password-123456"))).andExpect(status().isNotFound());
   String draft=json.writeValueAsString(java.util.Map.of("slug","deleted-image","title","image","excerpt","summary","category","notes","tags",java.util.List.of(),"body","![x](/api/media/"+id+")","version",0));
   mvc.perform(post("/api/admin/articles").with(httpBasic("author","test-password-123456")).with(csrf()).contentType(MediaType.APPLICATION_JSON).content(draft)).andExpect(status().isBadRequest());
   mvc.perform(get("/api/admin/media/trash")).andExpect(status().isUnauthorized());
   mvc.perform(get("/api/admin/media/trash").with(httpBasic("author","test-password-123456"))).andExpect(status().isOk()).andExpect(jsonPath("$[0].id").value(id));
   mvc.perform(post("/api/admin/media/{id}/restore",id).with(csrf())).andExpect(status().isUnauthorized());
   mvc.perform(post("/api/admin/media/{id}/restore",id).with(httpBasic("author","test-password-123456")).with(csrf())).andExpect(status().isNoContent());
   mvc.perform(get("/api/admin/media/{id}",id).with(httpBasic("author","test-password-123456"))).andExpect(status().isOk());
   mvc.perform(get("/api/media/{id}",id)).andExpect(status().isNotFound());
   mvc.perform(post("/api/admin/articles").with(httpBasic("author","test-password-123456")).with(csrf()).contentType(MediaType.APPLICATION_JSON).content(draft)).andExpect(status().isCreated());
 }
}
