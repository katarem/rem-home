package io.github.katarem.remhome.settings.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

import io.github.katarem.remhome.media.domain.ImageId;
import io.github.katarem.remhome.settings.domain.Settings;
import io.github.katarem.remhome.support.DatabaseCleaner;
import io.github.katarem.remhome.support.HeaderModeIntegrationTest;
import io.github.katarem.remhome.support.TestImages;
import java.time.Duration;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.function.Supplier;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Concurrent settings changes against the real database: each change waits for the one holding the settings, so none
 * is lost and no replaced wallpaper is left behind.
 */
@HeaderModeIntegrationTest
class ManageSettingsConcurrencyIT {

    private static final Duration BLOCKED_FOR = Duration.ofMillis(500);
    private static final Duration COMPLETION_TIMEOUT = Duration.ofSeconds(10);

    @Autowired
    private ManageSettings manageSettings;

    @Autowired
    private PlatformTransactionManager transactionManager;

    @Autowired
    private DatabaseCleaner databaseCleaner;

    @Autowired
    private JdbcClient jdbcClient;

    private final ExecutorService executor = Executors.newVirtualThreadPerTaskExecutor();
    private final CountDownLatch firstChangeApplied = new CountDownLatch(1);
    private final CountDownLatch commitFirstChange = new CountDownLatch(1);

    @BeforeEach
    void cleanDatabase() {
        databaseCleaner.clean();
    }

    @AfterEach
    void stopExecutor() {
        commitFirstChange.countDown();
        executor.shutdownNow();
    }

    /** Runs {@code change} in a transaction that stays open, holding the settings, until {@link #commitFirstChange}. */
    private CompletableFuture<Settings> startFirstChangeAndHoldIt(Supplier<Settings> change) {
        var transaction = new TransactionTemplate(transactionManager);
        return CompletableFuture.supplyAsync(
                () -> transaction.execute(status -> {
                    var settings = change.get();
                    firstChangeApplied.countDown();
                    awaitUninterruptibly(commitFirstChange);
                    return settings;
                }),
                executor);
    }

    private static void awaitUninterruptibly(CountDownLatch latch) {
        try {
            if (!latch.await(COMPLETION_TIMEOUT.toSeconds(), TimeUnit.SECONDS)) {
                throw new IllegalStateException("The test never released the first change");
            }
        } catch (InterruptedException interrupted) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException(interrupted);
        }
    }

    private void assertBlockedWhileFirstChangeIsOpen(CompletableFuture<?> secondChange) {
        await().during(BLOCKED_FOR).atMost(BLOCKED_FOR.multipliedBy(2)).until(() -> !secondChange.isDone());
    }

    private long imageCount() {
        return jdbcClient.sql("select count(*) from images").query(Long.class).single();
    }

    @Test
    void should_keep_both_changes_when_welcome_message_changes_while_wallpaper_is_being_set() throws Exception {
        // given
        var first = startFirstChangeAndHoldIt(() -> manageSettings.setWallpaper(TestImages.PNG));
        assertThat(firstChangeApplied.await(COMPLETION_TIMEOUT.toSeconds(), TimeUnit.SECONDS))
                .isTrue();

        // when
        var second = CompletableFuture.supplyAsync(() -> manageSettings.updateWelcomeMessage("Hello {name}"), executor);

        // then it waits for the wallpaper change, and both survive
        assertBlockedWhileFirstChangeIsOpen(second);
        commitFirstChange.countDown();
        var wallpaper =
                first.get(COMPLETION_TIMEOUT.toSeconds(), TimeUnit.SECONDS).wallpaperId();
        second.get(COMPLETION_TIMEOUT.toSeconds(), TimeUnit.SECONDS);
        var settings = manageSettings.get();
        assertThat(settings.welcomeMessage()).isEqualTo("Hello {name}");
        assertThat(settings.wallpaperId()).isPresent().isEqualTo(wallpaper);
        assertThat(imageCount()).isEqualTo(1);
    }

    @Test
    void should_delete_losing_wallpaper_when_two_wallpapers_are_set_concurrently() throws Exception {
        // given
        var first = startFirstChangeAndHoldIt(() -> manageSettings.setWallpaper(TestImages.PNG));
        assertThat(firstChangeApplied.await(COMPLETION_TIMEOUT.toSeconds(), TimeUnit.SECONDS))
                .isTrue();

        // when
        var second = CompletableFuture.supplyAsync(() -> manageSettings.setWallpaper(TestImages.GIF), executor);

        // then the second replaces the first, whose image is deleted
        assertBlockedWhileFirstChangeIsOpen(second);
        commitFirstChange.countDown();
        first.get(COMPLETION_TIMEOUT.toSeconds(), TimeUnit.SECONDS);
        var secondWallpaper = second.get(COMPLETION_TIMEOUT.toSeconds(), TimeUnit.SECONDS)
                .wallpaperId()
                .map(ImageId::value);
        assertThat(manageSettings.get().wallpaperId().map(ImageId::value)).isEqualTo(secondWallpaper);
        assertThat(imageCount()).isEqualTo(1);
        assertThat(jdbcClient
                        .sql("select content from images")
                        .query(byte[].class)
                        .single())
                .isEqualTo(TestImages.GIF);
    }
}
