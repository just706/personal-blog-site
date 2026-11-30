package com.just706.blog;

import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

@RestController
@Validated
public class ArticleController {
    private final ArticleService service;
    public ArticleController(ArticleService service) { this.service = service; }
    public record Version(@NotNull @PositiveOrZero Long version) {}
    @GetMapping("/api/articles")
    public ArticleService.ArticlePage list(@RequestParam(defaultValue="") @Size(max=200) String q,
        @RequestParam(defaultValue="") @Size(max=40) String tag,
        @RequestParam(defaultValue="0") @Min(0) int page, @RequestParam(defaultValue="10") @Min(1) @Max(100) int size) {
        return service.publications(q,tag,page,size);
    }
    @GetMapping("/api/articles/tags") public List<String> tags() { return service.publicTags(); }
    @GetMapping("/api/articles/{slug}") public ArticleService.Article article(@PathVariable String slug) { return service.publication(slug); }
    @GetMapping("/api/admin/articles") public List<ArticleService.Article> drafts() { return service.drafts(); }
    @GetMapping("/api/admin/articles/{id}") public ArticleService.Article draft(@PathVariable long id) { return service.draft(id); }
    @PostMapping("/api/admin/articles") @ResponseStatus(HttpStatus.CREATED)
    public ArticleService.Article create(@Valid @RequestBody ArticleInput in) { return service.create(in); }
    @PutMapping("/api/admin/articles/{id}") public ArticleService.Article save(@PathVariable long id, @Valid @RequestBody ArticleInput in) { return service.save(id,in); }
    @PostMapping("/api/admin/articles/{id}/publish") public ArticleService.Article publish(@PathVariable long id, @Valid @RequestBody Version v) { return service.publish(id,v.version()); }
    @PostMapping("/api/admin/articles/{id}/withdraw") @ResponseStatus(HttpStatus.NO_CONTENT)
    public void withdraw(@PathVariable long id, @Valid @RequestBody Version v) { service.withdraw(id,v.version()); }
    @PostMapping("/api/admin/articles/{id}/archive") public ArticleService.Article archive(@PathVariable long id,@Valid @RequestBody Version v) { return service.archive(id,v.version(),true); }
    @PostMapping("/api/admin/articles/{id}/restore") public ArticleService.Article restore(@PathVariable long id,@Valid @RequestBody Version v) { return service.archive(id,v.version(),false); }
}
