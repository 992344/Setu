package com.setu.service;

import com.setu.domain.AppUser;
import com.setu.domain.AuditLog;
import com.setu.domain.Voter;
import com.setu.repo.AuditLogRepository;
import com.setu.repo.VoterRepository;
import com.setu.web.ApiException;
import jakarta.persistence.criteria.Predicate;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.*;
import java.util.stream.Collectors;

@Service
public class VoterService {
    public static final Set<String> COLORS = Set.of("GREEN", "YELLOW", "RED");
    public static final Set<String> GROUP_COLUMNS = Set.of("surname", "houseNo", "section", "color", "gender",
            "ageGroup", "workStatus", "partNo", "relationType");

    private final VoterRepository voters;
    private final AuditLogRepository audit;
    private final FuzzyNameSearch fuzzy;

    public VoterService(VoterRepository voters, AuditLogRepository audit, FuzzyNameSearch fuzzy) {
        this.voters = voters;
        this.audit = audit;
        this.fuzzy = fuzzy;
    }

    /** Search results found by similar spelling rather than an exact match ("approximate": true in JSON). */
    public static class ApproximatePage<T> extends PageImpl<T> {
        ApproximatePage(List<T> content, Pageable pageable, long total) {
            super(content, pageable, total);
        }

        public boolean isApproximate() {
            return true;
        }
    }

    // ------------------------------------------------------------------ reading

    @Transactional(readOnly = true)
    public Page<VoterView> search(AppUser user, VoterFilter f, int page, int size) {
        size = Math.min(Math.max(size, 1), 200);
        var pageable = PageRequest.of(Math.max(page, 0), size, Sort.by("partNo", "serialNo"));
        Page<VoterView> exact = voters.findAll(spec(user, f, true), pageable).map(VoterView::of);
        if (exact.getTotalElements() > 0 || f == null || f.q() == null || !f.q().matches(".*[\\p{L}\\p{M}]{3,}.*")) return exact;

        // Nobody matched exactly: try names spelled similarly (KANSE -> KANASE, कणसे -> KANASE).
        List<Long> ids = fuzzy.similarIds(f.q(), allowedParts(user), 200);
        if (ids.isEmpty()) return exact;
        Map<Long, Integer> rank = new HashMap<>();
        for (int i = 0; i < ids.size(); i++) rank.put(ids.get(i), i);
        Specification<Voter> byId = (root, query, cb) -> root.get("id").in(ids);
        List<Voter> found = new ArrayList<>(voters.findAll(spec(user, f, false).and(byId)));
        found.sort(Comparator.comparingInt(v -> rank.get(v.getId())));
        int from = Math.min((int) pageable.getOffset(), found.size());
        int to = Math.min(from + size, found.size());
        return new ApproximatePage<>(found.subList(from, to).stream().map(VoterView::of).toList(), pageable, found.size());
    }

    @Transactional(readOnly = true)
    public VoterView get(AppUser user, Long id) {
        return VoterView.of(load(user, id));
    }

    /**
     * Everyone in the same family group, each labelled by how they relate to the selected voter
     * (father, mother, husband, wife, son, daughter, brother/sister, or family member).
     */
    @Transactional(readOnly = true)
    public Map<String, Object> family(AppUser user, Long id) {
        Voter self = load(user, id);
        Map<Long, Voter> members = new LinkedHashMap<>();
        if (self.getFamilyId() != null) voters.findByFamilyIdOrderBySerialNo(self.getFamilyId()).forEach(v -> members.put(v.getId(), v));
        members.put(self.getId(), self);
        Voter parentOrSpouse = self.getRelativeVoterId() == null ? null : voters.findById(self.getRelativeVoterId()).orElse(null);
        if (parentOrSpouse != null) members.putIfAbsent(parentOrSpouse.getId(), parentOrSpouse);
        voters.findByRelativeVoterId(self.getId()).forEach(v -> members.putIfAbsent(v.getId(), v));

        List<VoterView> list = new ArrayList<>();
        for (Voter v : members.values()) {
            if (!allowed(user, v)) continue;
            list.add(VoterView.of(v, label(self, v)));
        }
        list.sort(Comparator.comparing((VoterView v) -> v.id().equals(self.getId()) ? 0 : 1)
                .thenComparing(v -> v.age() == null ? 0 : -v.age()));
        Map<String, Object> res = new LinkedHashMap<>();
        res.put("voter", VoterView.of(self, "SELF"));
        res.put("familyId", self.getFamilyId());
        res.put("count", list.size());
        res.put("members", list);
        res.put("address", address(self));
        return res;
    }

    static String label(Voter self, Voter other) {
        if (other.getId().equals(self.getId())) return "SELF";
        String rel = self.getRelationType() == null ? "" : self.getRelationType();
        if (other.getId().equals(self.getRelativeVoterId())) {
            return switch (rel) {
                case "Father" -> "FATHER";
                case "Mother" -> "MOTHER";
                case "Husband" -> "HUSBAND";
                case "Wife" -> "WIFE";
                default -> "RELATIVE";
            };
        }
        if (self.getId().equals(other.getRelativeVoterId())) {
            String r = other.getRelationType() == null ? "" : other.getRelationType();
            if (r.equals("Husband")) return "WIFE";
            if (r.equals("Wife")) return "HUSBAND";
            if (r.equals("Father") || r.equals("Mother"))
                return "Female".equalsIgnoreCase(other.getGender()) ? "DAUGHTER" : "SON";
        }
        // both point at the same printed person (who may not be a voter in this list)
        String k1 = FamilyLinker.relativeKey(self), k2 = FamilyLinker.relativeKey(other);
        if (k1 != null && k1.equals(k2)) {
            String r2 = other.getRelationType();
            if (rel.equals(r2) && !rel.equals("Husband"))
                return "Female".equalsIgnoreCase(other.getGender()) ? "SISTER" : "BROTHER";
            if (rel.equals("Father") && "Husband".equals(r2)) return "MOTHER";
            if (rel.equals("Husband") && "Father".equals(r2))
                return "Female".equalsIgnoreCase(other.getGender()) ? "DAUGHTER" : "SON";
        }
        return "FAMILY_MEMBER";
    }

    static String address(Voter v) {
        List<String> parts = new ArrayList<>();
        if (v.getHouseNo() != null && !v.getHouseNo().isBlank()) parts.add("House " + v.getHouseNo());
        if (v.getSection() != null && !v.getSection().isBlank()) parts.add(v.getSection());
        return String.join(", ", parts);
    }

    @Transactional(readOnly = true)
    public Map<String, Object> stats(AppUser user, Integer partNo) {
        VoterFilter base = new VoterFilter(null, null, null, null, null, null, null, null, null, null, null, partNo, null, null, null);
        Map<String, Object> s = new LinkedHashMap<>();
        s.put("total", voters.count(spec(user, base)));
        s.put("male", count(user, base, "gender", "Male"));
        s.put("female", count(user, base, "gender", "Female"));
        s.put("green", count(user, base, "color", "GREEN"));
        s.put("yellow", count(user, base, "color", "YELLOW"));
        s.put("red", count(user, base, "color", "RED"));
        s.put("noColor", voters.count(spec(user, base).and((r, q, cb) -> cb.isNull(r.get("color")))));
        s.put("voted", voters.count(spec(user, base).and((r, q, cb) -> cb.isTrue(r.get("voted")))));
        s.put("withMobile", voters.count(spec(user, base).and((r, q, cb) -> cb.isNotNull(r.get("mobile")))));
        s.put("pendingWork", count(user, base, "workStatus", "PENDING"));
        s.put("doneWork", count(user, base, "workStatus", "DONE"));
        s.put("important", voters.count(spec(user, base).and((r, q, cb) -> cb.isTrue(r.get("important")))));
        s.put("needsReview", voters.count(spec(user, base).and((r, q, cb) -> cb.isTrue(r.get("needsReview")))));
        s.put("families", voters.findAll(spec(user, base)).stream()
                .map(Voter::getFamilyId).filter(Objects::nonNull).distinct().count());
        return s;
    }

    private long count(AppUser user, VoterFilter base, String field, String value) {
        return voters.count(spec(user, base).and((r, q, cb) -> cb.equal(r.get(field), value)));
    }

    /** Counts grouped by one column, largest groups first. */
    @Transactional(readOnly = true)
    public List<Map<String, Object>> groupBy(AppUser user, String column, VoterFilter f, int limit) {
        if (!GROUP_COLUMNS.contains(column)) throw ApiException.bad("Cannot group by " + column);
        List<Voter> all = voters.findAll(spec(user, f));
        Map<String, Long> counts = all.stream().collect(Collectors.groupingBy(v -> groupKey(v, column), Collectors.counting()));
        long total = all.size();
        return counts.entrySet().stream()
                .sorted(Map.Entry.<String, Long>comparingByValue().reversed())
                .limit(Math.max(limit, 1))
                .map(e -> {
                    Map<String, Object> m = new LinkedHashMap<>();
                    m.put("value", e.getKey());
                    m.put("count", e.getValue());
                    m.put("percent", total == 0 ? 0 : Math.round(e.getValue() * 1000.0 / total) / 10.0);
                    return m;
                }).toList();
    }

    private static String groupKey(Voter v, String column) {
        String k = switch (column) {
            case "surname" -> v.getSurname();
            case "houseNo" -> v.getHouseNo();
            case "section" -> v.getSection();
            case "color" -> v.getColor();
            case "gender" -> v.getGender();
            case "workStatus" -> v.getWorkStatus();
            case "relationType" -> v.getRelationType();
            case "partNo" -> v.getPartNo() == null ? null : String.valueOf(v.getPartNo());
            case "ageGroup" -> v.getAge() == null ? null : ageGroup(v.getAge());
            default -> null;
        };
        return k == null || k.isBlank() ? "(none)" : k;
    }

    static String ageGroup(int age) {
        if (age < 26) return "18-25";
        if (age < 36) return "26-35";
        if (age < 46) return "36-45";
        if (age < 61) return "46-60";
        return "60+";
    }

    // ------------------------------------------------------------------ updates

    /** Fields a worker may change. Unknown keys are rejected. */
    public static final Set<String> EDITABLE = Set.of("color", "voted", "important", "mobile", "notes", "work", "workStatus");
    /** Fields only an admin may correct (official roll data). */
    public static final Set<String> ADMIN_EDITABLE = Set.of("name", "relativeName", "relationType", "houseNo", "age",
            "gender", "section", "familyId", "needsReview");

    @Transactional
    public VoterView update(AppUser user, Long id, Map<String, Object> changes, String source) {
        Voter v = load(user, id);
        for (var e : changes.entrySet()) {
            String field = e.getKey();
            Object val = e.getValue();
            if (!EDITABLE.contains(field) && !(user.isAdmin() && ADMIN_EDITABLE.contains(field)))
                throw ApiException.bad("Field cannot be changed: " + field);
            String old = read(v, field);
            write(v, field, val);
            String now = read(v, field);
            if (!Objects.equals(old, now)) audit.save(new AuditLog(user, v.getId(), field, old, now, source));
        }
        v.setUpdatedBy(user.getName());
        v.setUpdatedAt(Instant.now());
        return VoterView.of(voters.save(v));
    }

    private static String read(Voter v, String f) {
        Object o = switch (f) {
            case "color" -> v.getColor();
            case "voted" -> v.isVoted();
            case "important" -> v.isImportant();
            case "mobile" -> v.getMobile();
            case "notes" -> v.getNotes();
            case "work" -> v.getWork();
            case "workStatus" -> v.getWorkStatus();
            case "name" -> v.getName();
            case "relativeName" -> v.getRelativeName();
            case "relationType" -> v.getRelationType();
            case "houseNo" -> v.getHouseNo();
            case "age" -> v.getAge();
            case "gender" -> v.getGender();
            case "section" -> v.getSection();
            case "familyId" -> v.getFamilyId();
            case "needsReview" -> v.isNeedsReview();
            default -> null;
        };
        return o == null ? null : String.valueOf(o);
    }

    private static void write(Voter v, String f, Object val) {
        String s = val == null ? null : String.valueOf(val).trim();
        if (s != null && (s.isEmpty() || s.equalsIgnoreCase("null"))) s = null;
        switch (f) {
            case "color" -> {
                String c = s == null ? null : s.toUpperCase();
                if (c != null && !COLORS.contains(c)) throw ApiException.bad("Colour must be GREEN, YELLOW or RED");
                v.setColor(c);
            }
            case "voted" -> v.setVoted(Boolean.parseBoolean(s));
            case "important" -> v.setImportant(Boolean.parseBoolean(s));
            case "needsReview" -> v.setNeedsReview(Boolean.parseBoolean(s));
            case "mobile" -> {
                String m = s == null ? null : s.replaceAll("\\D", "");
                if (m != null && m.length() > 10) m = m.substring(m.length() - 10);
                if (m != null && m.length() != 10) throw ApiException.bad("Mobile number must have 10 digits");
                v.setMobile(m);
            }
            case "notes" -> v.setNotes(s);
            case "work" -> {
                v.setWork(s);
                if (s != null && v.getWorkStatus() == null) v.setWorkStatus("PENDING");
                if (s == null) v.setWorkStatus(null);
            }
            case "workStatus" -> {
                String w = s == null ? null : s.toUpperCase();
                if (w != null && !Set.of("PENDING", "DONE").contains(w)) throw ApiException.bad("Work status must be PENDING or DONE");
                v.setWorkStatus(w);
            }
            case "name" -> v.setName(s);
            case "relativeName" -> v.setRelativeName(s);
            case "relationType" -> v.setRelationType(s);
            case "houseNo" -> v.setHouseNo(s);
            case "age" -> v.setAge(s == null ? null : Integer.parseInt(s));
            case "gender" -> v.setGender(s);
            case "section" -> v.setSection(s);
            case "familyId" -> v.setFamilyId(s);
            default -> throw ApiException.bad("Unknown field " + f);
        }
    }

    @Transactional(readOnly = true)
    public List<AuditLog> history(AppUser user, Long id) {
        load(user, id);
        return audit.findTop50ByVoterIdOrderByAtDesc(id);
    }

    // ------------------------------------------------------------------ helpers

    Voter load(AppUser user, Long id) {
        Voter v = voters.findById(id).orElseThrow(() -> ApiException.notFound("Voter not found: " + id));
        if (!allowed(user, v)) throw ApiException.forbidden("This voter is outside your assigned parts");
        return v;
    }

    static boolean allowed(AppUser user, Voter v) {
        Set<Integer> parts = allowedParts(user);
        return parts == null || (v.getPartNo() != null && parts.contains(v.getPartNo()));
    }

    /** null means all parts. */
    static Set<Integer> allowedParts(AppUser user) {
        if (user.isAdmin()) return null;
        String a = user.getAllowedParts();
        if (a == null || a.isBlank() || a.trim().equals("*")) return null;
        Set<Integer> out = new HashSet<>();
        for (String p : a.split(",")) {
            p = p.trim();
            if (p.matches("\\d+-\\d+")) {
                String[] ab = p.split("-");
                for (int i = Integer.parseInt(ab[0]); i <= Integer.parseInt(ab[1]); i++) out.add(i);
            } else if (p.matches("\\d+")) out.add(Integer.parseInt(p));
        }
        return out;
    }

    Specification<Voter> spec(AppUser user, VoterFilter f) {
        return spec(user, f, true);
    }

    /** useText=false skips the free-text part (q), keeping every other filter and the access check. */
    Specification<Voter> spec(AppUser user, VoterFilter f, boolean useText) {
        return (root, query, cb) -> {
            List<Predicate> p = new ArrayList<>();
            Set<Integer> parts = allowedParts(user);
            if (parts != null) p.add(parts.isEmpty() ? cb.disjunction() : root.get("partNo").in(parts));
            if (f == null) return cb.and(p.toArray(Predicate[]::new));
            if (useText && f.q() != null && !f.q().isBlank()) {
                List<Predicate> words = new ArrayList<>();
                for (String w : f.q().trim().toUpperCase().split("\\s+")) {
                    String like = "%" + w + "%";
                    words.add(cb.or(
                            cb.like(root.get("nameNorm"), like),
                            cb.like(cb.upper(root.get("relativeName")), like),
                            cb.like(cb.upper(root.get("epic")), like),
                            cb.like(cb.upper(root.get("houseNo")), w),
                            cb.like(root.get("mobile"), like)));
                }
                p.add(cb.and(words.toArray(Predicate[]::new)));
            }
            if (f.color() != null) {
                if (f.color().equalsIgnoreCase("NONE")) p.add(cb.isNull(root.get("color")));
                else p.add(cb.equal(root.get("color"), f.color().toUpperCase()));
            }
            if (f.voted() != null) p.add(cb.equal(root.get("voted"), f.voted()));
            if (f.important() != null) p.add(cb.equal(root.get("important"), f.important()));
            if (f.needsReview() != null) p.add(cb.equal(root.get("needsReview"), f.needsReview()));
            if (f.hasMobile() != null) p.add(f.hasMobile() ? cb.isNotNull(root.get("mobile")) : cb.isNull(root.get("mobile")));
            if (f.workStatus() != null) p.add(cb.equal(root.get("workStatus"), f.workStatus().toUpperCase()));
            if (f.surname() != null && !f.surname().isBlank()) p.add(cb.equal(root.get("surname"), f.surname().trim().toUpperCase()));
            if (f.houseNo() != null && !f.houseNo().isBlank()) p.add(cb.equal(cb.upper(root.get("houseNo")), f.houseNo().trim().toUpperCase()));
            if (f.section() != null && !f.section().isBlank()) p.add(cb.like(cb.upper(root.get("section")), "%" + f.section().trim().toUpperCase() + "%"));
            if (f.gender() != null && !f.gender().isBlank()) p.add(cb.equal(cb.upper(root.get("gender")), f.gender().trim().toUpperCase()));
            if (f.minAge() != null) p.add(cb.greaterThanOrEqualTo(root.get("age"), f.minAge()));
            if (f.maxAge() != null) p.add(cb.lessThanOrEqualTo(root.get("age"), f.maxAge()));
            if (f.partNo() != null) p.add(cb.equal(root.get("partNo"), f.partNo()));
            if (f.familyId() != null) p.add(cb.equal(root.get("familyId"), f.familyId()));
            return cb.and(p.toArray(Predicate[]::new));
        };
    }
}
