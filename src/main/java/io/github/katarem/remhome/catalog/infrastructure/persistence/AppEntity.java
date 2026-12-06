package io.github.katarem.remhome.catalog.infrastructure.persistence;

import io.github.katarem.remhome.catalog.domain.IconMode;
import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.PostLoad;
import jakarta.persistence.PostPersist;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import jakarta.persistence.Transient;
import java.time.Instant;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;
import org.jspecify.annotations.Nullable;
import org.springframework.data.domain.Persistable;

@Entity
@Table(name = "apps")
class AppEntity implements Persistable<UUID> {

    @Id
    private UUID id;

    @Column(name = "name", nullable = false)
    String name;

    @Column(name = "url", nullable = false)
    String url;

    @Column(name = "description", nullable = false)
    String description;

    @ElementCollection
    @CollectionTable(name = "app_required_groups", joinColumns = @JoinColumn(name = "app_id"))
    @Column(name = "group_name", nullable = false)
    Set<String> requiredGroups = new HashSet<>();

    @Column(name = "sort_order", nullable = false)
    int sortOrder;

    @Column(name = "open_in_new_tab", nullable = false)
    boolean openInNewTab;

    @Enumerated(EnumType.STRING)
    @Column(name = "icon_mode", nullable = false)
    IconMode iconMode;

    @Column(name = "icon_ref")
    @Nullable String iconRef;

    @Column(name = "icon_image_id")
    @Nullable UUID iconImageId;

    @Column(name = "icon_updated_at")
    @Nullable Instant iconUpdatedAt;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    /** Ids are assigned by the application: insert new apps without a previous select. */
    @Transient
    private boolean isNew;

    protected AppEntity() {}

    AppEntity(UUID id) {
        this.id = id;
        this.isNew = true;
    }

    @PrePersist
    void onCreate() {
        createdAt = Instant.now();
        updatedAt = createdAt;
    }

    @PreUpdate
    void onUpdate() {
        updatedAt = Instant.now();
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
}
