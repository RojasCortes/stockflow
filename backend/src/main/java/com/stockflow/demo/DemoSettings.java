package com.stockflow.demo;

import org.springframework.boot.context.properties.ConfigurationProperties;

/** The demo password is public by design: the sign-in page shows it. */
@ConfigurationProperties("stockflow.demo")
public record DemoSettings(boolean enabled, String email, String password) {
}
