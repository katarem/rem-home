package io.github.katarem.remhome.settings.infrastructure.persistence;

import org.springframework.data.jpa.repository.JpaRepository;

interface SpringDataSettingsRepository extends JpaRepository<SettingsEntity, Short> {}
