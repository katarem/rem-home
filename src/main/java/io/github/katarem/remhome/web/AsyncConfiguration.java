package io.github.katarem.remhome.web;

import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableAsync;

/** {@code @Async} methods run on the auto-configured application task executor (virtual threads). */
@Configuration(proxyBeanMethods = false)
@EnableAsync
class AsyncConfiguration {}
