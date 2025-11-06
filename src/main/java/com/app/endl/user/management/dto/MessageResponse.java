package com.app.endl.user.management.dto;

import lombok.Data;
import lombok.NoArgsConstructor;
import org.springframework.http.HttpStatus;

@Data
@NoArgsConstructor
public class MessageResponse {
    private String message;
    private Integer status;

    public MessageResponse(String message) {
        this.message = message;
        this.status = HttpStatus.OK.value();
    }

    public MessageResponse(String message, Integer status) {
        this.message = message;
        this.status = status;
    }
}