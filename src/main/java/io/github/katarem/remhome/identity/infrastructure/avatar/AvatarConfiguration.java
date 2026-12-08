package io.github.katarem.remhome.identity.infrastructure.avatar;

import io.github.katarem.remhome.identity.application.DirectoryPhotoReader;
import io.github.katarem.remhome.identity.application.PictureFetcher;
import io.github.katarem.remhome.identity.application.RefreshUserAvatar;
import io.github.katarem.remhome.identity.domain.UserAvatarRepository;
import io.github.katarem.remhome.identity.infrastructure.config.RemHomeProperties;
import io.github.katarem.remhome.media.domain.ImageRepository;
import java.time.Clock;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.transaction.support.TransactionOperations;

/**
 * Avatars from the LDAP directory photo, when a directory is configured, and from the OIDC {@code picture} claim. Only
 * active in OIDC mode: in header mode there is no sign-in event, so no directory is read and nothing is downloaded.
 */
@Configuration(proxyBeanMethods = false)
@ConditionalOnProperty(name = "rem-home.auth.mode", havingValue = "oidc")
class AvatarConfiguration {

    private static final Logger log = LoggerFactory.getLogger(AvatarConfiguration.class);

    @Bean
    HttpPictureFetcher httpPictureFetcher(RemHomeProperties properties, AvatarProperties avatar) {
        var hostPolicy = new AvatarHostPolicy(properties.auth().oidc().issuerUri(), avatar.allowedHosts());
        return new HttpPictureFetcher(hostPolicy, avatar.timeout());
    }

    /** No connection at startup: an unreachable directory must not prevent rem-home from starting. */
    @Bean
    DirectoryPhotoReader directoryPhotoReader(LdapProperties ldap) {
        if (!ldap.isEnabled()) {
            return DirectoryPhotoReader.DISABLED;
        }
        log.info("Avatars read from the LDAP directory {}", ldap.url());
        return new LdapDirectoryPhotoReader(ldap);
    }

    @Bean
    RefreshUserAvatar refreshUserAvatar(
            UserAvatarRepository avatars,
            ImageRepository images,
            PictureFetcher pictureFetcher,
            DirectoryPhotoReader directoryPhotoReader,
            TransactionOperations transactions,
            AvatarProperties avatar) {
        return new RefreshUserAvatar(
                avatars,
                images,
                pictureFetcher,
                directoryPhotoReader,
                transactions,
                Clock.systemUTC(),
                avatar.maxAge());
    }

    @Bean
    UserAvatarRefreshListener userAvatarRefreshListener(RefreshUserAvatar refreshUserAvatar) {
        return new UserAvatarRefreshListener(refreshUserAvatar);
    }
}
