package com.vims.notification.contoller;


import com.vims.notification.service.NotificationReadService;
import com.vims.user.entity.User;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Repository;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.util.Map;

@RestController
@RequestMapping("/api/notifications")
@RequiredArgsConstructor
public class NotificationReadController {
    private final NotificationReadService readService;
    // 1) 개별 읽음
    @PatchMapping("/{id}/read")
    public Map<String, Object> readOne(
            @AuthenticationPrincipal User user,
            @PathVariable Long id
    ) {
        if (user == null) throw new ResponseStatusException(HttpStatus.UNAUTHORIZED);
        var result = readService.readOne(user.getId(), id);
        return Map.of("updated", result.updated(), "unread", result.unread());
    }
    // 2) 커서 이하 일괄 읽음
    @PatchMapping("/read-up-to")
    public Map<String, Object> readUpTo(
            @AuthenticationPrincipal User user,
            @RequestParam("cursor") Long cursor
    ) {
        if (user == null) throw new ResponseStatusException(HttpStatus.UNAUTHORIZED);
        var result = readService.readUpTo(user.getId(), cursor);
        return Map.of("updated", result.updated(), "unread", result.unread());
    }

}
