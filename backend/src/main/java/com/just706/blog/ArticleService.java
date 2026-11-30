package com.just706.blog;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Locale;
import java.util.TreeSet;
import org.springframework.dao.EmptyResultDataAccessException;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.jdbc.support.KeyHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class ArticleService {
    public record Article(Long id, Long version, String slug, String title, String excerpt, String category,
                          List<String> tags, String body, OffsetDateTime date, boolean published, boolean archived) {}
    private final JdbcTemplate db;
    private final ObjectMapper json;
    private final MediaService media;
    public ArticleService(JdbcTemplate db, ObjectMapper json, MediaService media) { this.db = db; this.json = json; this.media=media; }
    private String encode(List<String> tags) {
        try { return json.writeValueAsString(tags); }
        catch (JsonProcessingException e) { throw new IllegalArgumentException("Invalid tags", e); }
    }
    private Article map(ResultSet rs, int row) throws SQLException {
        try {
            return new Article(rs.getLong("id"), rs.getLong("version"), rs.getString("slug"), rs.getString("title"),
                rs.getString("excerpt"), rs.getString("category"), json.readValue(rs.getString("tags"), new TypeReference<List<String>>() {}),
                rs.getString("body"), rs.getObject("date", OffsetDateTime.class), rs.getBoolean("published"), rs.getBoolean("archived"));
        } catch (JsonProcessingException e) { throw new SQLException("Invalid stored tags", e); }
    }
    private static final String DRAFT = "SELECT d.*, d.updated_at AS date, EXISTS(SELECT 1 FROM article_publication p WHERE p.article_id=d.id) AS published FROM article_draft d";
    private static final String PUBLIC = "SELECT article_id AS id, 0 AS version, slug,title,excerpt,category,tags,body,published_at AS date, TRUE AS published, FALSE AS archived FROM article_publication";
    public List<Article> drafts() { return db.query(DRAFT + " ORDER BY d.updated_at DESC", this::map); }
    public Article draft(long id) {
        try { return db.queryForObject(DRAFT + " WHERE d.id=?", this::map, id); }
        catch (EmptyResultDataAccessException e) { throw new ResponseStatusException(HttpStatus.NOT_FOUND); }
    }
    public record ArticlePage(List<Article> items, long total, int page, int size) {}
    private String escape(String value) { return value.replace("!", "!!").replace("%", "!%").replace("_", "!_"); }
    public ArticlePage publications(String query, String tag, int page, int size) {
        String term = "%" + escape(query.toLowerCase(Locale.ROOT)) + "%";
        String tagTerm = tag.isBlank() ? "%" : "%" + escape(encode(List.of(tag)).substring(1, encode(List.of(tag)).length()-1)) + "%";
        String filter = " WHERE LOWER(title || ' ' || excerpt || ' ' || tags) LIKE ? ESCAPE '!' AND tags LIKE ? ESCAPE '!'";
        Long total = db.queryForObject("SELECT COUNT(*) FROM article_publication" + filter, Long.class, term, tagTerm);
        List<Article> items = db.query(PUBLIC + filter + " ORDER BY published_at DESC, article_id DESC LIMIT ? OFFSET ?",
            this::map, term, tagTerm, size, (long) page * size);
        return new ArticlePage(items, total == null ? 0 : total, page, size);
    }
    public List<String> publicTags() {
        TreeSet<String> tags = new TreeSet<>();
        db.query("SELECT tags FROM article_publication", rs -> {
            try { tags.addAll(json.readValue(rs.getString(1), new TypeReference<List<String>>() {})); }
            catch (JsonProcessingException e) { throw new SQLException("Invalid stored tags", e); }
        });
        return List.copyOf(tags);
    }
    public Article publication(String slug) {
        try { return db.queryForObject(PUBLIC + " WHERE slug=?", this::map, slug); }
        catch (EmptyResultDataAccessException e) { throw new ResponseStatusException(HttpStatus.NOT_FOUND); }
    }
    @Transactional
    public Article create(ArticleInput in) {
        media.lockReferences(in.body());
        KeyHolder key = new GeneratedKeyHolder();
        db.update(con -> {
            var ps = con.prepareStatement("INSERT INTO article_draft(slug,title,excerpt,category,tags,body) VALUES(?,?,?,?,?,?)", new String[]{"id"});
            ps.setString(1,in.slug()); ps.setString(2,in.title()); ps.setString(3,in.excerpt());
            ps.setString(4,in.category()); ps.setString(5,encode(in.tags())); ps.setString(6,in.body()); return ps;
        }, key);
        return draft(key.getKey().longValue());
    }
    @Transactional
    public Article save(long id, ArticleInput in) {
        if (in.version() == null) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "version is required");
        Article old = lock(id);
        if (!old.version().equals(in.version())) throw new ResponseStatusException(HttpStatus.CONFLICT, "Draft changed");
        media.lockReferences(in.body());
        Boolean everPublished = db.queryForObject("SELECT ever_published FROM article_draft WHERE id=?", Boolean.class, id);
        if (Boolean.TRUE.equals(everPublished) && !old.slug().equals(in.slug())) throw new ResponseStatusException(HttpStatus.CONFLICT, "Published slug cannot be changed");
        db.update("UPDATE article_draft SET slug=?,title=?,excerpt=?,category=?,tags=?,body=?,version=version+1,updated_at=CURRENT_TIMESTAMP WHERE id=?",
            in.slug(),in.title(),in.excerpt(),in.category(),encode(in.tags()),in.body(),id);
        return draft(id);
    }
    private Article lock(long id) {
        try { db.queryForObject("SELECT id FROM article_draft WHERE id=? FOR UPDATE", Long.class, id); return draft(id); }
        catch (EmptyResultDataAccessException e) { throw new ResponseStatusException(HttpStatus.NOT_FOUND); }
    }
    @Transactional
    public Article publish(long id, long version) {
        Article current = lock(id);
        if (current.version() != version) throw new ResponseStatusException(HttpStatus.CONFLICT, "Draft changed");
        if (current.archived()) throw new ResponseStatusException(HttpStatus.CONFLICT, "Restore archived content before publishing");
        media.replaceReferences("article",id,current.body());
        int updated = db.update("UPDATE article_publication SET slug=?,title=?,excerpt=?,category=?,tags=?,body=?,updated_at=CURRENT_TIMESTAMP WHERE article_id=?",
            current.slug(),current.title(),current.excerpt(),current.category(),encode(current.tags()),current.body(),id);
        if (updated == 0) db.update("INSERT INTO article_publication(article_id,slug,title,excerpt,category,tags,body) VALUES(?,?,?,?,?,?,?)",
            id,current.slug(),current.title(),current.excerpt(),current.category(),encode(current.tags()),current.body());
        db.update("UPDATE article_draft SET ever_published=TRUE WHERE id=?", id);
        return draft(id);
    }
    @Transactional
    public void withdraw(long id, long version) {
        Article current = lock(id);
        if (current.version() != version) throw new ResponseStatusException(HttpStatus.CONFLICT, "Draft changed");
        media.removeReferences("article",id);
        db.update("DELETE FROM article_publication WHERE article_id=?", id);
    }
    @Transactional
    public Article archive(long id, long version, boolean archived) {
        Article current = lock(id);
        if (current.version() != version) throw new ResponseStatusException(HttpStatus.CONFLICT, "Draft changed");
        if (current.archived() == archived) return current;
        if (archived) {
            media.removeReferences("article",id);
            db.update("DELETE FROM article_publication WHERE article_id=?", id);
        }
        db.update("UPDATE article_draft SET archived=?,version=version+1,updated_at=CURRENT_TIMESTAMP WHERE id=?",archived,id);
        return draft(id);
    }
}
