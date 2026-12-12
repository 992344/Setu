package com.setu.web;

import com.setu.service.AuthService;
import com.setu.security.CurrentUser;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
public class AuthController {
    private final AuthService auth;

    public AuthController(AuthService auth) {
        this.auth = auth;
    }

    public record ActivateReq(@NotBlank String mobile, @NotBlank String code, @NotBlank String pin, @NotBlank String deviceId) {}
    public record LoginReq(@NotBlank String mobile, @NotBlank String pin, @NotBlank String deviceId) {}

    @GetMapping("/")
    public Map<String, String> root() {
        return Map.of("app", "Setu", "status", "ok");
    }

    @PostMapping("/api/auth/activate")
    public Map<String, Object> activate(@Valid @RequestBody ActivateReq r) {
        return auth.activate(r.mobile(), r.code(), r.pin(), r.deviceId());
    }

    @PostMapping("/api/auth/login")
    public Map<String, Object> login(@Valid @RequestBody LoginReq r) {
        return auth.login(r.mobile(), r.pin(), r.deviceId());
    }

    @GetMapping("/api/me")
    public AuthService.UserView me() {
        return AuthService.UserView.of(CurrentUser.get());
    }
}
