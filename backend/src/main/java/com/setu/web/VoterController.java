package com.setu.web;

import com.setu.domain.AuditLog;
import com.setu.domain.PartInfo;
import com.setu.repo.PartInfoRepository;
import com.setu.security.CurrentUser;
import com.setu.service.VoterFilter;
import com.setu.service.VoterService;
import com.setu.service.VoterView;
import org.springframework.data.domain.Page;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api")
public class VoterController {
    private final VoterService voters;
    private final PartInfoRepository parts;

    public VoterController(VoterService voters, PartInfoRepository parts) {
        this.voters = voters;
        this.parts = parts;
    }

    @GetMapping("/voters")
    public Page<VoterView> list(@RequestParam(required = false) String q,
                                @RequestParam(required = false) String color,
                                @RequestParam(required = false) Boolean voted,
                                @RequestParam(required = false) Boolean hasMobile,
                                @RequestParam(required = false) String workStatus,
                                @RequestParam(required = false) String surname,
                                @RequestParam(required = false) String houseNo,
                                @RequestParam(required = false) String section,
                                @RequestParam(required = false) String gender,
                                @RequestParam(required = false) Integer minAge,
                                @RequestParam(required = false) Integer maxAge,
                                @RequestParam(required = false) Integer partNo,
                                @RequestParam(required = false) Boolean important,
                                @RequestParam(required = false) Boolean needsReview,
                                @RequestParam(required = false) String familyId,
                                @RequestParam(defaultValue = "0") int page,
                                @RequestParam(defaultValue = "50") int size) {
        var f = new VoterFilter(q, color, voted, hasMobile, workStatus, surname, houseNo, section, gender, minAge, maxAge,
                partNo, important, needsReview, familyId);
        return voters.search(CurrentUser.get(), f, page, size);
    }

    @GetMapping("/voters/{id}")
    public VoterView get(@PathVariable Long id) {
        return voters.get(CurrentUser.get(), id);
    }

    @GetMapping("/voters/{id}/family")
    public Map<String, Object> family(@PathVariable Long id) {
        return voters.family(CurrentUser.get(), id);
    }

    @GetMapping("/voters/{id}/history")
    public List<AuditLog> history(@PathVariable Long id) {
        return voters.history(CurrentUser.get(), id);
    }

    @PatchMapping("/voters/{id}")
    public VoterView update(@PathVariable Long id, @RequestBody Map<String, Object> changes) {
        return voters.update(CurrentUser.get(), id, changes, "APP");
    }

    @GetMapping("/stats")
    public Map<String, Object> stats(@RequestParam(required = false) Integer partNo) {
        return voters.stats(CurrentUser.get(), partNo);
    }

    @GetMapping("/groups")
    public List<Map<String, Object>> groups(@RequestParam String column,
                                            @RequestParam(required = false) String color,
                                            @RequestParam(required = false) Integer partNo,
                                            @RequestParam(defaultValue = "100") int limit) {
        var f = new VoterFilter(null, color, null, null, null, null, null, null, null, null, null, partNo, null, null, null);
        return voters.groupBy(CurrentUser.get(), column, f, limit);
    }

    @GetMapping("/parts")
    public List<PartInfo> parts() {
        return parts.findAll();
    }
}
