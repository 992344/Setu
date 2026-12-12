package com.setu.service;

import com.setu.domain.AppUser;
import com.setu.repo.AppUserRepository;
import com.setu.security.JwtService;
import com.setu.web.ApiException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.security.SecureRandom;
import java.util.Map;

/**
 * Login flow:
 * 1. Admin creates a user (mobile + name) and gets a one-time activation code.
 * 2. Worker activates once with mobile + code, sets a 4-6 digit PIN; the account is bound to that phone.
 * 3. Later logins use mobile + PIN from the same phone.
 */
@Service
public class AuthService {
    private static final String CODE_CHARS = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789";
    private static final SecureRandom RND = new SecureRandom();

    private final AppUserRepository users;
    private final PasswordEncoder encoder;
    private final JwtService jwt;

    public AuthService(AppUserRepository users, PasswordEncoder encoder, JwtService jwt) {
        this.users = users;
        this.encoder = encoder;
        this.jwt = jwt;
    }

    public static String newCode() {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < 8; i++) sb.append(CODE_CHARS.charAt(RND.nextInt(CODE_CHARS.length())));
        return sb.toString();
    }

    @Transactional
    public Map<String, Object> activate(String mobile, String code, String pin, String deviceId) {
        AppUser u = users.findByMobile(clean(mobile)).orElseThrow(() -> ApiException.unauthorized("Mobile number not registered"));
        if (!u.isActive()) throw ApiException.forbidden("Your account is blocked by the admin");
        if (u.getActivationCode() == null || !u.getActivationCode().equalsIgnoreCase(code.trim()))
            throw ApiException.unauthorized("Wrong activation code");
        checkPin(pin);
        u.setPinHash(encoder.encode(pin));
        u.setDeviceId(deviceId);
        u.setActivationCode(null);
        users.save(u);
        return session(u);
    }

    @Transactional
    public Map<String, Object> login(String mobile, String pin, String deviceId) {
        AppUser u = users.findByMobile(clean(mobile)).orElseThrow(() -> ApiException.unauthorized("Wrong mobile or PIN"));
        if (!u.isActive()) throw ApiException.forbidden("Your account is blocked by the admin");
        if (u.getPinHash() == null) throw ApiException.unauthorized("Activate the app first with your activation code");
        if (!encoder.matches(pin, u.getPinHash())) throw ApiException.unauthorized("Wrong mobile or PIN");
        if (u.getDeviceId() != null && !u.getDeviceId().equals(deviceId))
            throw ApiException.forbidden("This account is linked to another phone. Ask the admin to reset it.");
        return session(u);
    }

    private Map<String, Object> session(AppUser u) {
        return Map.of("token", jwt.issue(u), "user", UserView.of(u));
    }

    private static void checkPin(String pin) {
        if (pin == null || !pin.matches("\\d{4,6}")) throw ApiException.bad("PIN must be 4 to 6 digits");
    }

    public static String clean(String mobile) {
        String m = mobile == null ? "" : mobile.replaceAll("\\D", "");
        if (m.length() > 10) m = m.substring(m.length() - 10);
        return m;
    }

    public record UserView(Long id, String name, String mobile, String role, boolean active, String allowedParts,
                           boolean activated, String activationCode, String lastActiveAt, String createdAt) {
        public static UserView of(AppUser u) {
            return new UserView(u.getId(), u.getName(), u.getMobile(), u.getRole().name(), u.isActive(),
                    u.getAllowedParts(), u.getPinHash() != null, u.getActivationCode(),
                    u.getLastActiveAt() == null ? null : u.getLastActiveAt().toString(),
                    u.getCreatedAt() == null ? null : u.getCreatedAt().toString());
        }
    }
}
