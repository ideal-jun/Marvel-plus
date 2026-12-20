package com.marvel.auth.listener;

import com.marvel.auth.session.SessionRevocations;
import com.marvel.system.api.event.OnlineUserCleanEvent;
import lombok.RequiredArgsConstructor;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class OnlineUserCleanListener {
    private final SessionRevocations revocations;

    @EventListener
    public void record(OnlineUserCleanEvent event) {
        revocations.register(event.userIds());
    }
}
