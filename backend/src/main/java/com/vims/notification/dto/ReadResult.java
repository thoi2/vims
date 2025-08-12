package com.vims.notification.dto;


import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.Setter;


public record ReadResult (
        int updated,
        long unread
){ }
