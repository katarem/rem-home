package io.github.katarem.remhome.media.infrastructure.persistence;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.PostLoad;
import jakarta.persistence.PostPersist;
import jakarta.persistence.Table;
import jakarta.persistence.Transient;
import java.time.Instant;
import java.util.UUID;
import org.springframework.data.domain.Persistable;

@Entity
@Table(name = "images")
class ImageEntity implements Persistable<UUID> {

    @Id
    private UUID id;

    @Column(name = "content_type", nullable = false)
    private String contentType;

    @Column(name = "content", nullable = false)
    private byte[] content;

    @Column(name = "sha256", nullable = false)
    private String sha256;

    @Column(name = "size_bytes", nullable = false)
    private int sizeBytes;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    /** Images are immutable and their ids are assigned by the application: insert without a previous select. */
    @Transient
    private boolean isNew;

    protected ImageEntity() {}

    ImageEntity(UUID id, String contentType, byte[] content, String sha256, Instant createdAt) {
        this.id = id;
        this.contentType = contentType;
        this.content = content;
        this.sha256 = sha256;
        this.sizeBytes = content.length;
        this.createdAt = createdAt;
        this.isNew = true;
    }

    @PostLoad
    @PostPersist
    void markNotNew() {
        isNew = false;
    }

    @Override
    public UUID getId() {
        return id;
    }

    @Override
    public boolean isNew() {
        return isNew;
    }

    String contentType() {
        return contentType;
    }

    byte[] content() {
        return content;
    }

    String sha256() {
        return sha256;
    }
}
