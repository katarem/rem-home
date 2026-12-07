package io.github.katarem.remhome.identity.infrastructure.avatar;

import io.github.katarem.remhome.identity.application.PictureFetcher;
import io.github.katarem.remhome.identity.application.RefreshUserAvatar;
import io.github.katarem.remhome.identity.domain.UserAvatarRepository;
import io.github.katarem.remhome.identity.infrastructure.config.RemHomeProperties;
import io.github.katarem.remhome.media.domain.ImageRepository;
import java.time.Clock;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.transaction.support.TransactionOperations;

/**
 * Avatars from the OIDC {@code picture} claim. Only active in OIDC mode: in header mode there is no picture, so
 * nothing is ever downloaded.
 */
@Configuration(proxyBeanMethods = false)
@ConditionalOnProperty(name = "rem-home.auth.mode", havingValue = "oidc")
class AvatarConfiguration {

    @Bean
    HttpPictureFetcher httpPictureFetcher(RemHomeProperties properties, AvatarProperties avatar) {
        var hostPolicy = new AvatarHostPolicy(properties.auth().oidc().issuerUri(), avatar.allowedHosts());
        return new HttpPictureFetcher(hostPolicy, avatar.timeout());
    }

    @Bean
    RefreshUserAvatar refreshUserAvatar(
            UserAvatarRepository avatars,
            ImageRepository images,
            PictureFetcher pictureFetcher,
            TransactionOperations transactions,
            AvatarProperties avatar) {
        return new RefreshUserAvatar(avatars, images, pictureFetcher, transactions, Clock.systemUTC(), avatar.maxAge());
    }

    @Bean
    UserAvatarRefreshListener userAvatarRefreshListener(RefreshUserAvatar refreshUserAvatar) {
        return new UserAvatarRefreshListener(refreshUserAvatar);
    }
}
