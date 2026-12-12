package com.setu.service;

import com.setu.domain.AppUser;
import com.setu.domain.PartInfo;
import com.setu.domain.PdfImport;
import com.setu.domain.Voter;
import com.setu.repo.AppUserRepository;
import com.setu.repo.PartInfoRepository;
import com.setu.repo.PdfImportRepository;
import com.setu.repo.VoterRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

/**
 * First start: creates the admin and a demo worker, and loads the Kameri (part 187) sample
 * list so the demo works before any PDF is uploaded.
 */
@Component
public class Bootstrap {
    private static final Logger log = LoggerFactory.getLogger(Bootstrap.class);

    private final AppUserRepository users;
    private final VoterRepository voters;
    private final PartInfoRepository parts;
    private final FamilyLinker linker;
    private final PdfImportRepository imports;
    private final String adminMobile, adminCode, workerMobile, workerCode;
    private final boolean seed;

    public Bootstrap(AppUserRepository users, VoterRepository voters, PartInfoRepository parts, FamilyLinker linker, PdfImportRepository imports,
                     @Value("${setu.admin.mobile}") String adminMobile,
                     @Value("${setu.admin.code}") String adminCode,
                     @Value("${setu.demo-worker.mobile}") String workerMobile,
                     @Value("${setu.demo-worker.code}") String workerCode,
                     @Value("${setu.seed.enabled:true}") boolean seed) {
        this.users = users;
        this.voters = voters;
        this.parts = parts;
        this.linker = linker;
        this.imports = imports;
        this.adminMobile = adminMobile;
        this.adminCode = adminCode;
        this.workerMobile = workerMobile;
        this.workerCode = workerCode;
        this.seed = seed;
    }

    @EventListener(ApplicationReadyEvent.class)
    @Transactional
    public void init() throws Exception {
        createUser("Admin", adminMobile, adminCode, AppUser.Role.ADMIN);
        createUser("Demo Karyakarta", workerMobile, workerCode, AppUser.Role.WORKER);
        if (seed && voters.count() == 0) loadSample();
        // An import still "processing" at startup was cut off by a restart (e.g. out of memory): close it so it can be retried.
        for (PdfImport imp : imports.findByStatus(PdfImport.Status.PROCESSING)) {
            imp.setStatus(PdfImport.Status.FAILED);
            imp.setMessage("सर्व्हर मध्येच restart झाला. PDF पुन्हा अपलोड करा.");
            imp.setFinishedAt(Instant.now());
            imports.save(imp);
            log.warn("Marked interrupted import {} as failed", imp.getId());
        }
    }

    private void createUser(String name, String mobile, String code, AppUser.Role role) {
        String m = AuthService.clean(mobile);
        if (m.isBlank() || users.findByMobile(m).isPresent()) return;
        AppUser u = new AppUser();
        u.setName(name);
        u.setMobile(m);
        u.setRole(role);
        u.setActivationCode(code.toUpperCase());
        users.save(u);
        log.info("Created {} user {} (activation code set from configuration)", role, m);
    }

    private void loadSample() throws Exception {
        var res = new ClassPathResource("seed/part187_kameri.csv");
        if (!res.exists()) {
            log.info("No sample voter file bundled; upload a voter-list PDF from the admin screen.");
            return;
        }
        List<Voter> list = new ArrayList<>();
        try (var r = new BufferedReader(new InputStreamReader(res.getInputStream(), StandardCharsets.UTF_8))) {
            String line = r.readLine(); // header
            while ((line = r.readLine()) != null) {
                List<String> c = csv(line);
                if (c.size() < 9) continue;
                Voter v = new Voter();
                v.setPartNo(187);
                v.setSerialNo(Integer.parseInt(c.get(0)));
                v.setEpic(blank(c.get(1)));
                v.setName(blank(c.get(2)));
                v.setRelationType(blank(c.get(3)));
                v.setRelativeName(blank(c.get(4)));
                v.setHouseNo(FamilyLinker.cleanHouse(c.get(5)));
                v.setAge(c.get(6).isBlank() ? null : Integer.parseInt(c.get(6)));
                v.setGender(blank(c.get(7)));
                v.setSection(blank(c.get(8)));
                v.setSurname(ImportService.surname(v.getName()));
                v.setNeedsReview(v.getEpic() == null || v.getName() == null || v.getRelativeName() == null
                        || v.getAge() == null || v.getGender() == null);
                list.add(v);
            }
        }
        voters.saveAll(list);
        linker.link(list);
        voters.saveAll(list);

        PartInfo p = new PartInfo();
        p.setPartNo(187);
        p.setAssembly("284 - SHIRALA");
        p.setVillage("KAMERI");
        p.setPollingStation("187 - Kameri, Old Grampanchayat Building, Facing South, Kameri");
        p.setSections("1-Gayakwad Galli Tujarapur Rasta | 2-Kadam Galli Tujarapur Rasta | 3-Pawar Bol Tujarapur Rasta"
                + " | 4-Harijan Vada Tujarapur Rasta | 5-Gavandar Tujarapur Rasta | 6-Jadhav Galli, Kameri");
        parts.save(p);
        log.info("Loaded {} sample voters for part 187 (Kameri)", list.size());
    }

    private static String blank(String s) {
        return s == null || s.isBlank() ? null : s.trim();
    }

    /** Minimal CSV split that understands double-quoted fields. */
    static List<String> csv(String line) {
        List<String> out = new ArrayList<>();
        StringBuilder cur = new StringBuilder();
        boolean q = false;
        for (int i = 0; i < line.length(); i++) {
            char ch = line.charAt(i);
            if (ch == '"') {
                if (q && i + 1 < line.length() && line.charAt(i + 1) == '"') { cur.append('"'); i++; }
                else q = !q;
            } else if (ch == ',' && !q) {
                out.add(cur.toString());
                cur.setLength(0);
            } else cur.append(ch);
        }
        out.add(cur.toString());
        return out;
    }
}
