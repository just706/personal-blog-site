package com.just706.blog;

import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.Set;
import java.util.HashSet;
import java.util.UUID;
import java.util.regex.Pattern;
import javax.imageio.ImageIO;
import javax.imageio.ImageReader;
import javax.imageio.stream.ImageInputStream;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

@Service
public class MediaService {
 public record Uploaded(String id,String url,String contentType,long size) {}
 public record Image(byte[] bytes,String contentType) {}
 public record MediaItem(String id,String name,String contentType,long size,boolean inUse) {}
 private static final long MAX=5L*1024*1024;
 private static final Pattern REFERENCE=Pattern.compile("/api/media/([0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12})(?![0-9a-z-])");
 private final JdbcTemplate db; private final Path root;
 public MediaService(JdbcTemplate db,@Value("${blog.media-directory}") String directory) {
   this.db=db; this.root=Path.of(directory).toAbsolutePath().normalize();
 }
 public Uploaded upload(MultipartFile file) {
   if(file.isEmpty() || file.getSize()>MAX) throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"invalid_image");
   String id=UUID.randomUUID().toString(); Path target=root.resolve(id);
   try {
     byte[] bytes=file.getBytes(); String type=typeOf(bytes);
     try(ImageInputStream stream=ImageIO.createImageInputStream(new ByteArrayInputStream(bytes))) {
       var readers=ImageIO.getImageReaders(stream);
       if(!readers.hasNext()) throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"invalid_image");
       ImageReader reader=readers.next();
       try {
         reader.setInput(stream,true,true);
         int width=reader.getWidth(0),height=reader.getHeight(0);
         if(width<1||height<1||(long)width*height>20_000_000L) throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"invalid_image");
         BufferedImage decoded=reader.read(0);
         if(decoded==null) throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"invalid_image");
       } finally { reader.dispose(); }
     } catch(IOException|RuntimeException e) {
       if(e instanceof ResponseStatusException status) throw status;
       throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"invalid_image");
     }
     Files.createDirectories(root);
     Files.write(target,bytes,StandardOpenOption.CREATE_NEW);
     String name=file.getOriginalFilename()==null?"image":file.getOriginalFilename().replaceAll("[\\\\/\\p{Cntrl}]","_");
     if(name.length()>255) name=name.substring(0,255);
     try { db.update("INSERT INTO media(id,content_type,original_name,size_bytes) VALUES(?,?,?,?)",id,type,name,bytes.length); }
     catch(RuntimeException e) { Files.deleteIfExists(target); throw e; }
     return new Uploaded(id,"/api/media/"+id,type,bytes.length);
   } catch(IOException e) { throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,"media_unavailable"); }
 }
 private String typeOf(byte[] b) {
   if(b.length>=8 && (b[0]&255)==0x89 && b[1]==0x50 && b[2]==0x4e && b[3]==0x47 && b[4]==0x0d && b[5]==0x0a && b[6]==0x1a && b[7]==0x0a) return "image/png";
   if(b.length>=3 && (b[0]&255)==0xff && (b[1]&255)==0xd8 && (b[2]&255)==0xff) return "image/jpeg";
   if(b.length>=6 && b[0]=='G' && b[1]=='I' && b[2]=='F' && b[3]=='8' && (b[4]=='7'||b[4]=='9') && b[5]=='a') return "image/gif";
   throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"invalid_image");
 }
 public Image read(String id,boolean author) {
   try { if(!UUID.fromString(id).toString().equals(id)) throw new IllegalArgumentException(); }
   catch(IllegalArgumentException e) { throw new ResponseStatusException(HttpStatus.NOT_FOUND); }
   var rows=db.query("SELECT content_type FROM media WHERE id=? AND deleted=FALSE"+(author?"":" AND EXISTS (SELECT 1 FROM media_reference r WHERE r.media_id=media.id)"),
       (rs,n)->rs.getString(1),id);
   if(rows.isEmpty()) throw new ResponseStatusException(HttpStatus.NOT_FOUND);
   try { return new Image(Files.readAllBytes(root.resolve(id)),rows.get(0)); }
   catch(IOException e) { throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,"media_unavailable"); }
 }
 public void replaceReferences(String kind,long contentId,String body) {
   Set<String> ids=lockReferences(body);
   removeReferences(kind,contentId);
   for(String id:ids) db.update("INSERT INTO media_reference(media_id,content_kind,content_id) VALUES(?,?,?)",id,kind,contentId);
 }
 public void removeReferences(String kind,long contentId) { db.update("DELETE FROM media_reference WHERE content_kind=? AND content_id=?",kind,contentId); }
 public Set<String> lockReferences(String body) {
   Set<String> ids=new java.util.TreeSet<>(); var matcher=REFERENCE.matcher(body);
   while(matcher.find()) ids.add(matcher.group(1));
   for(String id:ids) {
     var rows=db.query("SELECT id FROM media WHERE id=? AND deleted=FALSE FOR UPDATE",(rs,n)->rs.getString(1),id);
     if(rows.isEmpty()) throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"unknown_media");
   }
   return ids;
 }
 private boolean used(String id) {
   String needle="/api/media/"+id;
   return Boolean.TRUE.equals(db.queryForObject("SELECT EXISTS(SELECT 1 FROM media_reference WHERE media_id=?) OR EXISTS(SELECT 1 FROM article_draft WHERE POSITION(? IN body)>0) OR EXISTS(SELECT 1 FROM project_draft WHERE POSITION(? IN body)>0)",Boolean.class,id,needle,needle));
 }
 public java.util.List<MediaItem> list() {
   return db.query("SELECT id,original_name,content_type,size_bytes FROM media WHERE deleted=FALSE ORDER BY created_at DESC",(rs,n)->new MediaItem(rs.getString(1),rs.getString(2),rs.getString(3),rs.getLong(4),false))
      .stream().map(m->new MediaItem(m.id(),m.name(),m.contentType(),m.size(),used(m.id()))).toList();
 }
 public java.util.List<MediaItem> trash() {
   return db.query("SELECT id,original_name,content_type,size_bytes FROM media WHERE deleted=TRUE ORDER BY created_at DESC",(rs,n)->new MediaItem(rs.getString(1),rs.getString(2),rs.getString(3),rs.getLong(4),false));
 }
 @Transactional public void restore(String id) {
   try { if(!UUID.fromString(id).toString().equals(id)) throw new IllegalArgumentException(); }
   catch(IllegalArgumentException e) { throw new ResponseStatusException(HttpStatus.NOT_FOUND); }
   var rows=db.query("SELECT size_bytes FROM media WHERE id=? AND deleted=TRUE FOR UPDATE",(rs,n)->rs.getLong(1),id);
   if(rows.isEmpty()) throw new ResponseStatusException(HttpStatus.NOT_FOUND);
   Path file=root.resolve(id);
   try {
     if(Files.isSymbolicLink(file) || !Files.isRegularFile(file) || Files.size(file)!=rows.get(0))
       throw new ResponseStatusException(HttpStatus.CONFLICT,"media_file_missing");
   } catch(IOException e) { throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,"media_unavailable"); }
   db.update("UPDATE media SET deleted=FALSE WHERE id=?",id);
 }
 @Transactional public void delete(String id) {
   try { if(!UUID.fromString(id).toString().equals(id)) throw new IllegalArgumentException(); }
   catch(IllegalArgumentException e) { throw new ResponseStatusException(HttpStatus.NOT_FOUND); }
   var rows=db.query("SELECT id FROM media WHERE id=? AND deleted=FALSE FOR UPDATE",(rs,n)->rs.getString(1),id);
   if(rows.isEmpty()) throw new ResponseStatusException(HttpStatus.NOT_FOUND);
   if(used(id)) throw new ResponseStatusException(HttpStatus.CONFLICT,"media_in_use");
   db.update("UPDATE media SET deleted=TRUE WHERE id=?",id);
 }
}
