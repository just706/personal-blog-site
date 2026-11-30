package com.just706.blog;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.List;
import org.springframework.dao.EmptyResultDataAccessException;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.jdbc.support.KeyHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class ProjectService {
 public record Project(Long id, Long version, String slug, String name, String subtitle, String description,
     String status, String number, List<String> tags, String body, boolean published, boolean archived) {}
 private final JdbcTemplate db;
 private final ObjectMapper json;
 private final MediaService media;
 public ProjectService(JdbcTemplate db, ObjectMapper json, MediaService media) { this.db=db; this.json=json; this.media=media; }
 private String encode(List<String> tags) {
   try { return json.writeValueAsString(tags); } catch(JsonProcessingException e) { throw new IllegalArgumentException(e); }
 }
 private Project map(ResultSet rs, int row) throws SQLException {
   try { return new Project(rs.getLong("id"),rs.getLong("version"),rs.getString("slug"),rs.getString("name"),
       rs.getString("subtitle"),rs.getString("description"),rs.getString("status"),rs.getString("number"),
       json.readValue(rs.getString("tags"),new TypeReference<List<String>>() {}),rs.getString("body"),rs.getBoolean("published"),rs.getBoolean("archived")); }
   catch(JsonProcessingException e) { throw new SQLException("Invalid stored tags",e); }
 }
 private static final String DRAFT="SELECT d.*, EXISTS(SELECT 1 FROM project_publication p WHERE p.project_id=d.id) AS published FROM project_draft d";
 private static final String PUBLIC="SELECT project_id AS id, 0 AS version, slug,name,subtitle,description,status,number,tags,body,TRUE AS published,FALSE AS archived FROM project_publication";
 public List<Project> drafts() { return db.query(DRAFT+" ORDER BY d.updated_at DESC",this::map); }
 public List<Project> publications() { return db.query(PUBLIC+" ORDER BY number, project_id",this::map); }
 public Project draft(long id) {
   try { return db.queryForObject(DRAFT+" WHERE d.id=?",this::map,id); }
   catch(EmptyResultDataAccessException e) { throw new ResponseStatusException(HttpStatus.NOT_FOUND); }
 }
 public Project publication(String slug) {
   try { return db.queryForObject(PUBLIC+" WHERE slug=?",this::map,slug); }
   catch(EmptyResultDataAccessException e) { throw new ResponseStatusException(HttpStatus.NOT_FOUND); }
 }
 @Transactional public Project create(ProjectInput in) {
   media.lockReferences(in.body());
   KeyHolder key=new GeneratedKeyHolder();
   db.update(con -> { var ps=con.prepareStatement("INSERT INTO project_draft(slug,name,subtitle,description,status,number,tags,body) VALUES(?,?,?,?,?,?,?,?)",new String[]{"id"});
     ps.setString(1,in.slug());ps.setString(2,in.name());ps.setString(3,in.subtitle());ps.setString(4,in.description());
     ps.setString(5,in.status());ps.setString(6,in.number());ps.setString(7,encode(in.tags()));ps.setString(8,in.body()); return ps; },key);
   return draft(key.getKey().longValue());
 }
 private Project lock(long id) {
   try { db.queryForObject("SELECT id FROM project_draft WHERE id=? FOR UPDATE",Long.class,id); return draft(id); }
   catch(EmptyResultDataAccessException e) { throw new ResponseStatusException(HttpStatus.NOT_FOUND); }
 }
 @Transactional public Project save(long id, ProjectInput in) {
   if(in.version()==null) throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"version is required");
   Project old=lock(id);
   if(!old.version().equals(in.version())) throw new ResponseStatusException(HttpStatus.CONFLICT,"Draft changed");
   media.lockReferences(in.body());
   Boolean ever=db.queryForObject("SELECT ever_published FROM project_draft WHERE id=?",Boolean.class,id);
   if(Boolean.TRUE.equals(ever) && !old.slug().equals(in.slug())) throw new ResponseStatusException(HttpStatus.CONFLICT,"Published slug cannot be changed");
   db.update("UPDATE project_draft SET slug=?,name=?,subtitle=?,description=?,status=?,number=?,tags=?,body=?,version=version+1,updated_at=CURRENT_TIMESTAMP WHERE id=?",
     in.slug(),in.name(),in.subtitle(),in.description(),in.status(),in.number(),encode(in.tags()),in.body(),id);
   return draft(id);
 }
 @Transactional public Project publish(long id,long version) {
   Project d=lock(id); if(d.version()!=version) throw new ResponseStatusException(HttpStatus.CONFLICT,"Draft changed");
   if(d.archived()) throw new ResponseStatusException(HttpStatus.CONFLICT,"Restore archived content before publishing");
   media.replaceReferences("project",id,d.body());
   int n=db.update("UPDATE project_publication SET slug=?,name=?,subtitle=?,description=?,status=?,number=?,tags=?,body=?,updated_at=CURRENT_TIMESTAMP WHERE project_id=?",
     d.slug(),d.name(),d.subtitle(),d.description(),d.status(),d.number(),encode(d.tags()),d.body(),id);
   if(n==0) db.update("INSERT INTO project_publication(project_id,slug,name,subtitle,description,status,number,tags,body) VALUES(?,?,?,?,?,?,?,?,?)",
     id,d.slug(),d.name(),d.subtitle(),d.description(),d.status(),d.number(),encode(d.tags()),d.body());
   db.update("UPDATE project_draft SET ever_published=TRUE WHERE id=?",id); return draft(id);
 }
 @Transactional public void withdraw(long id,long version) {
   Project d=lock(id); if(d.version()!=version) throw new ResponseStatusException(HttpStatus.CONFLICT,"Draft changed");
   media.removeReferences("project",id);
   db.update("DELETE FROM project_publication WHERE project_id=?",id);
 }
 @Transactional public Project archive(long id,long version,boolean archived) {
   Project d=lock(id); if(d.version()!=version) throw new ResponseStatusException(HttpStatus.CONFLICT,"Draft changed");
   if(d.archived()==archived) return d;
   if(archived) { media.removeReferences("project",id); db.update("DELETE FROM project_publication WHERE project_id=?",id); }
   db.update("UPDATE project_draft SET archived=?,version=version+1,updated_at=CURRENT_TIMESTAMP WHERE id=?",archived,id);
   return draft(id);
 }
}
