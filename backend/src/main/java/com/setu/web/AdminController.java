package com.setu.web;

import com.setu.domain.AppUser;
import com.setu.domain.AuditLog;
import com.setu.domain.PdfImport;
import com.setu.repo.AppUserRepository;
import com.setu.repo.AuditLogRepository;
import com.setu.repo.PdfImportRepository;
import com.setu.security.CurrentUser;
import com.setu.service.AuthService;
import com.setu.service.ImportService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;
import java.util.Map;

/** Admin only (see SecurityConfig): users, PDF imports and the change log. */
@RestController
@RequestMapping("/api/admin")
public class AdminController {
    private final AppUserRepository users;
    private final PdfImportRepository imports;
    private final AuditLogRepository audit;
    private final ImportService importer;

    public AdminController(AppUserRepository users, PdfImportRepository imports, AuditLogRepository audit, ImportService importer) {
        this.users = users;
        this.imports = imports;
        this.audit = audit;
        this.importer = importer;
    }

    // ---------------- users

    public record NewUser(@NotBlank String name, @NotBlank String mobile, String role, String allowedParts) {}

    @GetMapping("/users")
    public List<AuthService.UserView> users() {
        return users.findAll().stream().map(AuthService.UserView::of).toList();
    }

    @PostMapping("/users")
    public AuthService.UserView create(@Valid @RequestBody NewUser r) {
        String mobile = AuthService.clean(r.mobile());
        if (mobile.length() != 10) throw ApiException.bad("Mobile number must have 10 digits");
        if (users.findByMobile(mobile).isPresent()) throw ApiException.bad("This mobile number is already registered");
        AppUser u = new AppUser();
        u.setName(r.name().trim());
        u.setMobile(mobile);
        u.setRole("ADMIN".equalsIgnoreCase(r.role()) ? AppUser.Role.ADMIN : AppUser.Role.WORKER);
        u.setAllowedParts(r.allowedParts() == null || r.allowedParts().isBlank() ? "*" : r.allowedParts().trim());
        u.setActivationCode(AuthService.newCode());
        return AuthService.UserView.of(users.save(u));
    }

    @PatchMapping("/users/{id}")
    public AuthService.UserView update(@PathVariable Long id, @RequestBody Map<String, Object> ch) {
        AppUser u = users.findById(id).orElseThrow(() -> ApiException.notFound("User not found"));
        AppUser me = CurrentUser.get();
        if (ch.containsKey("active")) {
            boolean active = Boolean.parseBoolean(String.valueOf(ch.get("active")));
            if (!active && u.getId().equals(me.getId())) throw ApiException.bad("You cannot block yourself");
            u.setActive(active);
        }
        if (ch.containsKey("name")) u.setName(String.valueOf(ch.get("name")));
        if (ch.containsKey("allowedParts")) u.setAllowedParts(String.valueOf(ch.get("allowedParts")));
        if (ch.containsKey("role")) {
            if (u.getId().equals(me.getId())) throw ApiException.bad("You cannot change your own role");
            u.setRole("ADMIN".equalsIgnoreCase(String.valueOf(ch.get("role"))) ? AppUser.Role.ADMIN : AppUser.Role.WORKER);
        }
        if (Boolean.parseBoolean(String.valueOf(ch.getOrDefault("reset", "false")))) {
            // new phone or forgotten PIN: clear PIN and device, issue a new activation code
            u.setPinHash(null);
            u.setDeviceId(null);
            u.setActivationCode(AuthService.newCode());
        }
        return AuthService.UserView.of(users.save(u));
    }

    @DeleteMapping("/users/{id}")
    public Map<String, Boolean> delete(@PathVariable Long id) {
        if (id.equals(CurrentUser.get().getId())) throw ApiException.bad("You cannot delete yourself");
        users.deleteById(id);
        return Map.of("deleted", true);
    }

    // ---------------- PDF imports

    @PostMapping(value = "/imports", consumes = "multipart/form-data")
    public PdfImport upload(@RequestParam("file") MultipartFile file) throws Exception {
        ImportService.Accepted a = importer.accept(file, CurrentUser.get());
        importer.process(a.imp().getId(), a.file());
        return a.imp();
    }

    @GetMapping("/imports")
    public List<PdfImport> imports() {
        return imports.findTop20ByOrderByCreatedAtDesc();
    }

    @GetMapping("/imports/{id}")
    public PdfImport importStatus(@PathVariable Long id) {
        return imports.findById(id).orElseThrow(() -> ApiException.notFound("Import not found"));
    }

    // ---------------- change log

    @GetMapping("/audit")
    public List<AuditLog> audit() {
        return audit.findTop100ByOrderByAtDesc();
    }
}
