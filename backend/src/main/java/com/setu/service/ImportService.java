package com.setu.service;

import com.setu.domain.AppUser;
import com.setu.domain.PartInfo;
import com.setu.domain.PdfImport;
import com.setu.domain.Voter;
import com.setu.repo.PartInfoRepository;
import com.setu.repo.PdfImportRepository;
import com.setu.repo.VoterRepository;
import com.setu.web.ApiException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.multipart.MultipartFile;

import java.io.File;
import java.nio.file.Files;
import java.time.Instant;
import java.time.format.DateTimeFormatter;
import java.time.ZoneOffset;
import java.util.*;

/** Turns an uploaded PDF into voter rows. Campaign data of existing voters (matched by EPIC) is kept. */
@Service
public class ImportService {
    private static final Logger log = LoggerFactory.getLogger(ImportService.class);

    private final PdfImportRepository imports;
    private final VoterRepository voters;
    private final PartInfoRepository parts;
    private final OcrService ocr;
    private final StorageService storage;
    private final FamilyLinker linker;
    private final TransactionTemplate tx;

    public ImportService(PdfImportRepository imports, VoterRepository voters, PartInfoRepository parts, OcrService ocr,
                         StorageService storage, FamilyLinker linker, TransactionTemplate tx) {
        this.imports = imports;
        this.voters = voters;
        this.parts = parts;
        this.ocr = ocr;
        this.storage = storage;
        this.linker = linker;
        this.tx = tx;
    }

    public record Accepted(PdfImport imp, File file) {}

    /** Saves the upload and returns at once; call {@link #process} next to read it in the background. */
    public Accepted accept(MultipartFile file, AppUser user) throws Exception {
        if (file.isEmpty()) throw ApiException.bad("Empty file");
        String name = Optional.ofNullable(file.getOriginalFilename()).orElse("roll.pdf");
        if (!name.toLowerCase().endsWith(".pdf")) throw ApiException.bad("Only PDF files are supported");
        File tmp = File.createTempFile("roll-", ".pdf");
        file.transferTo(tmp);

        PdfImport imp = new PdfImport();
        imp.setFileName(name);
        imp.setUploadedBy(user.getName());
        return new Accepted(imports.save(imp), tmp);
    }

    @Async
    public void process(Long importId, File pdf) {
        PdfImport imp = imports.findById(importId).orElseThrow();
        try {
            // Keep a copy of the original PDF in Supabase Storage (best effort), in the background so the upload answers fast.
            String stamp = DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss").withZone(ZoneOffset.UTC).format(Instant.now());
            imp.setStoragePath(storage.upload(stamp + "-" + imp.getFileName().replaceAll("[^A-Za-z0-9._-]", "_"), Files.readAllBytes(pdf.toPath())));
            imports.save(imp);
            OcrService.Result res = ocr.read(pdf, done -> {
                imp.setPagesDone(done);
                imports.save(imp);
            });
            imp.setPagesTotal(res.pages());
            if (res.rows().isEmpty()) throw new IllegalStateException("No voter boxes found. Is this an electoral roll PDF?");
            Integer partNo = res.partNo() == null ? 0 : res.partNo();
            tx.executeWithoutResult(s -> save(imp, res, partNo));
            imp.setStatus(PdfImport.Status.DONE);
            imp.setMessage("Read " + res.rows().size() + " voters from part " + partNo);
        } catch (Exception e) {
            log.error("Import {} failed", importId, e);
            imp.setStatus(PdfImport.Status.FAILED);
            imp.setMessage(e.getMessage());
        } finally {
            imp.setFinishedAt(Instant.now());
            imports.save(imp);
            pdf.delete();
        }
    }

    private void save(PdfImport imp, OcrService.Result res, Integer partNo) {
        int created = 0, updated = 0, review = 0;
        for (OcrService.Row r : res.rows()) {
            Voter v = r.epic() == null ? null : voters.findByEpic(r.epic()).orElse(null);
            if (v == null && r.serial() != null) v = voters.findByPartNoAndSerialNo(partNo, r.serial()).stream().findFirst().orElse(null);
            if (v == null) {
                v = new Voter();
                created++;
            } else updated++;
            if (r.epic() != null) v.setEpic(r.epic());
            v.setPartNo(partNo);
            v.setSerialNo(r.serial());
            v.setName(r.name());
            v.setRelationType(r.relation());
            v.setRelativeName(r.relativeName());
            v.setHouseNo(r.houseNo());
            v.setAge(r.age());
            v.setGender(r.gender());
            v.setSection(r.section());
            v.setSurname(surname(r.name()));
            v.setNeedsReview(r.needsReview());
            if (r.needsReview()) review++;
            voters.save(v);
        }
        List<Voter> all = voters.findByPartNoOrderBySerialNo(partNo);
        linker.link(all);
        voters.saveAll(all);

        PartInfo p = parts.findById(partNo).orElseGet(PartInfo::new);
        p.setPartNo(partNo);
        if (res.assembly() != null) p.setAssembly(res.assembly());
        if (res.village() != null) p.setVillage(res.village());
        if (res.pollingStation() != null) p.setPollingStation(res.pollingStation());
        if (!res.sections().isEmpty()) p.setSections(String.join(" | ", res.sections()));
        parts.save(p);

        imp.setPartNo(partNo);
        imp.setAssembly(res.assembly());
        imp.setVillage(res.village());
        imp.setPollingStation(res.pollingStation());
        imp.setVotersFound(res.rows().size());
        imp.setVotersNew(created);
        imp.setVotersUpdated(updated);
        imp.setNeedsReview(review);
    }

    public static String surname(String name) {
        if (name == null || name.isBlank()) return null;
        String[] t = name.trim().toUpperCase().split("\\s+");
        return t[t.length - 1].replaceAll("[^A-Z]", "");
    }
}
