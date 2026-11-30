CREATE TABLE media (
 id VARCHAR(36) PRIMARY KEY,
 content_type VARCHAR(30) NOT NULL,
 original_name VARCHAR(255) NOT NULL,
 size_bytes BIGINT NOT NULL,
 created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);
CREATE TABLE media_reference (
 media_id VARCHAR(36) NOT NULL REFERENCES media(id),
 content_kind VARCHAR(10) NOT NULL,
 content_id BIGINT NOT NULL,
 PRIMARY KEY (media_id, content_kind, content_id)
);
