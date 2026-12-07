package io.github.katarem.remhome.identity.application;

import io.github.katarem.remhome.media.domain.Image;
import java.util.Optional;

/** Downloads user pictures over the network. */
public interface PictureFetcher {

    /**
     * The image at {@code pictureUrl}, validated (supported format detected from its bytes, within
     * {@link Image#MAX_AVATAR_BYTES}); empty when it cannot or must not be obtained. Failures are never thrown.
     */
    Optional<Image> fetch(String pictureUrl);
}
