package com.just706.blog;
import jakarta.validation.constraints.*;
import java.util.List;
public record ProjectInput(
 @NotBlank @Size(max=160) @Pattern(regexp="[a-z0-9]+(?:-[a-z0-9]+)*") String slug,
 @NotBlank @Size(max=200) String name, @NotBlank @Size(max=300) String subtitle,
 @NotBlank @Size(max=500) String description, @NotBlank @Size(max=100) String status,
 @NotBlank @Size(max=20) String number, @NotNull @Size(max=20) List<@NotBlank @Size(max=40) String> tags,
 @NotBlank @Size(max=200000) String body, @PositiveOrZero Long version) {}
