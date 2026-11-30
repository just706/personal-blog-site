package com.just706.blog;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
@RestController
public class ProjectController {
 private final ProjectService service;
 public ProjectController(ProjectService service) { this.service=service; }
 @GetMapping("/api/projects") public List<ProjectService.Project> list() { return service.publications(); }
 @GetMapping("/api/projects/{slug}") public ProjectService.Project detail(@PathVariable String slug) { return service.publication(slug); }
 @GetMapping("/api/admin/projects") public List<ProjectService.Project> drafts() { return service.drafts(); }
 @GetMapping("/api/admin/projects/{id}") public ProjectService.Project draft(@PathVariable long id) { return service.draft(id); }
 @PostMapping("/api/admin/projects") @ResponseStatus(HttpStatus.CREATED) public ProjectService.Project create(@Valid @RequestBody ProjectInput in) { return service.create(in); }
 @PutMapping("/api/admin/projects/{id}") public ProjectService.Project save(@PathVariable long id,@Valid @RequestBody ProjectInput in) { return service.save(id,in); }
 @PostMapping("/api/admin/projects/{id}/publish") public ProjectService.Project publish(@PathVariable long id,@Valid @RequestBody ArticleController.Version v) { return service.publish(id,v.version()); }
 @PostMapping("/api/admin/projects/{id}/withdraw") @ResponseStatus(HttpStatus.NO_CONTENT)
 public void withdraw(@PathVariable long id,@Valid @RequestBody ArticleController.Version v) { service.withdraw(id,v.version()); }
 @PostMapping("/api/admin/projects/{id}/archive") public ProjectService.Project archive(@PathVariable long id,@Valid @RequestBody ArticleController.Version v) { return service.archive(id,v.version(),true); }
 @PostMapping("/api/admin/projects/{id}/restore") public ProjectService.Project restore(@PathVariable long id,@Valid @RequestBody ArticleController.Version v) { return service.archive(id,v.version(),false); }
}
