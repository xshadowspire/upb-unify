package com.upbunify.logging;

import jakarta.annotation.PreDestroy;
import org.springframework.stereotype.Component;

@Component
class CustomLoggerLifecycle {

    @PreDestroy
    void onDestroy() {
        CustomLogger.getInstance().shutdownGracefully();
    }
}
