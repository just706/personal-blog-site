package com.just706.blog;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
@RestController
public class MediaController {
 private final MediaService media;
 public MediaController(MediaService media) { this.media=media; }
 @PostMapping("/api/admin/media") @ResponseStatus(HttpStatus.CREATED)
 public MediaService.Uploaded upload(@RequestParam("file") MultipartFile file) { return media.upload(file); }
 @GetMapping("/api/admin/media") public java.util.List<MediaService.MediaItem> list() { return media.list(); }
 @GetMapping("/api/admin/media/trash") public java.util.List<MediaService.MediaItem> trash() { return media.trash(); }
 @PostMapping("/api/admin/media/{id}/restore") @ResponseStatus(HttpStatus.NO_CONTENT) public void restore(@PathVariable String id) { media.restore(id); }
 @DeleteMapping("/api/admin/media/{id}") @ResponseStatus(HttpStatus.NO_CONTENT) public void delete(@PathVariable String id) { media.delete(id); }
 @GetMapping("/api/admin/media/{id}") public ResponseEntity<byte[]> privateImage(@PathVariable String id) { return image(id,true); }
 @GetMapping("/api/media/{id}") public ResponseEntity<byte[]> publicImage(@PathVariable String id) { return image(id,false); }
 private ResponseEntity<byte[]> image(String id,boolean author) {
   var data=media.read(id,author);
   return ResponseEntity.ok().cacheControl(CacheControl.noStore()).header("X-Content-Type-Options","nosniff")
       .contentType(MediaType.parseMediaType(data.contentType())).body(data.bytes());
 }
}
