package com.setu.domain;

import jakarta.persistence.*;
import java.time.Instant;

/** One uploaded voter-list PDF and the result of reading it. */
@Entity
@Table(name = "pdf_imports")
public class PdfImport {
    public enum Status { PROCESSING, DONE, FAILED }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    private String fileName;
    private String storagePath;
    @Enumerated(EnumType.STRING)
    private Status status = Status.PROCESSING;
    private Integer partNo;
    private String assembly;
    private String village;
    @Column(length = 500)
    private String pollingStation;
    private int pagesTotal;
    private int pagesDone;
    private int votersFound;
    private int votersNew;
    private int votersUpdated;
    private int needsReview;
    @Column(length = 1000)
    private String message;
    private String uploadedBy;
    private Instant createdAt = Instant.now();
    private Instant finishedAt;

    public Long getId() { return id; }
    public String getFileName() { return fileName; }
    public void setFileName(String v) { fileName = v; }
    public String getStoragePath() { return storagePath; }
    public void setStoragePath(String v) { storagePath = v; }
    public Status getStatus() { return status; }
    public void setStatus(Status v) { status = v; }
    public Integer getPartNo() { return partNo; }
    public void setPartNo(Integer v) { partNo = v; }
    public String getAssembly() { return assembly; }
    public void setAssembly(String v) { assembly = v; }
    public String getVillage() { return village; }
    public void setVillage(String v) { village = v; }
    public String getPollingStation() { return pollingStation; }
    public void setPollingStation(String v) { pollingStation = v; }
    public int getPagesTotal() { return pagesTotal; }
    public void setPagesTotal(int v) { pagesTotal = v; }
    public int getPagesDone() { return pagesDone; }
    public void setPagesDone(int v) { pagesDone = v; }
    public int getVotersFound() { return votersFound; }
    public void setVotersFound(int v) { votersFound = v; }
    public int getVotersNew() { return votersNew; }
    public void setVotersNew(int v) { votersNew = v; }
    public int getVotersUpdated() { return votersUpdated; }
    public void setVotersUpdated(int v) { votersUpdated = v; }
    public int getNeedsReview() { return needsReview; }
    public void setNeedsReview(int v) { needsReview = v; }
    public String getMessage() { return message; }
    public void setMessage(String v) { message = v; }
    public String getUploadedBy() { return uploadedBy; }
    public void setUploadedBy(String v) { uploadedBy = v; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getFinishedAt() { return finishedAt; }
    public void setFinishedAt(Instant v) { finishedAt = v; }
}
