package com.shreyas.cicd_intelligence_platform.dto;

import lombok.Data;

@Data
public class LoginRequest {
    private String username;
    private String password;
}