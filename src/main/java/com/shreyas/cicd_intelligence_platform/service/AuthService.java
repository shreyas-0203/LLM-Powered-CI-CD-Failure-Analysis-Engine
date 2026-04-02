package com.shreyas.cicd_intelligence_platform.service;

import com.shreyas.cicd_intelligence_platform.dto.AuthResponse;
import com.shreyas.cicd_intelligence_platform.dto.LoginRequest;
import com.shreyas.cicd_intelligence_platform.entity.User;
import com.shreyas.cicd_intelligence_platform.repository.UserRepository;
import com.shreyas.cicd_intelligence_platform.security.JwtUtil;
import lombok.RequiredArgsConstructor;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class AuthService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final AuthenticationManager authenticationManager;
    private final JwtUtil jwtUtil;

    public AuthResponse register(String username, String password, User.Role role) {
        User user = User.builder()
                .username(username)
                .password(passwordEncoder.encode(password))
                .role(role)
                .build();
        userRepository.save(user);
        String token = jwtUtil.generateToken(username, role.name());
        return new AuthResponse(token, username, role.name());
    }

    public AuthResponse login(LoginRequest request) {
        authenticationManager.authenticate(
                new UsernamePasswordAuthenticationToken(
                        request.getUsername(),
                        request.getPassword()));
        User user = userRepository.findByUsername(request.getUsername())
                .orElseThrow();
        String token = jwtUtil.generateToken(
                user.getUsername(),
                user.getRole().name());
        return new AuthResponse(token, user.getUsername(), user.getRole().name());
    }
}