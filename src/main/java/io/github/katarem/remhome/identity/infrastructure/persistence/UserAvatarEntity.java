package io.github.katarem.remhome.identity.infrastructure.persistence;

import io.github.katarem.remhome.identity.domain.UserAvatar;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.PostLoad;
import jakarta.persistence.PostPersist;
import jakarta.persistence.Table;
import jakarta.persistence.Transient;
import java.time.Instant;
import java.util.UUID;
import org.jspecify.annotations.Nullable;
import org.springframework.data.domain.Persistable;

@Entity
@Table(name = "user_avatars")
class UserAvatarEntity implements Persistable<String> {

    @Id
    private String username;

    @Column(name = "image_id", nullable = false)
    UUID imageId;

    @Enumerated(EnumType.STRING)
    @Column(name = "source", nullable = false)
    UserAvatar.Source source;

    @Column(name = "source_url")
    @Nullable String sourceUrl;

    @Column(name = "fetched_at", nullable = false)
    Instant fetchedAt;

    /** The username is the key: insert a new avatar without a previous select. */
    @Transient
    private boolean isNew;

    protected UserAvatarEntity() {}

    UserAvatarEntity(String username) {
        this.username = username;
        this.isNew = true;
    }

    @PostLoad
    @PostPersist
    void markNotNew() {
        isNew = false;
    }

    @Override
    public String getId() {
        return username;
    }

    @Override
    public boolean isNew() {
        return isNew;
    }
}
