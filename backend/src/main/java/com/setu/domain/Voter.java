package com.setu.domain;

import jakarta.persistence.*;
import java.time.Instant;

/**
 * One voter. The first block of fields comes from the official roll (PDF) and only an
 * admin may correct it. The second block is campaign data that workers update.
 */
@Entity
@Table(name = "voters", indexes = {
        @Index(name = "idx_voter_part_serial", columnList = "partNo,serialNo"),
        @Index(name = "idx_voter_family", columnList = "familyId"),
        @Index(name = "idx_voter_name", columnList = "nameNorm")
})
public class Voter {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    // ---- official roll data ----
    private Integer partNo;
    private Integer serialNo;
    @Column(unique = true, length = 20)
    private String epic;
    private String name;
    private String nameNorm;
    /** Father / Husband / Mother / Wife / Other, as printed on the roll. */
    private String relationType;
    private String relativeName;
    private String houseNo;
    private Integer age;
    private String gender;
    private String surname;
    private String section;
    private String familyId;
    /** Voter row that matched relativeName (father, mother or husband), when found. */
    private Long relativeVoterId;
    private boolean needsReview;

    // ---- campaign data ----
    /** GREEN, YELLOW, RED or null. */
    @Column(length = 10)
    private String color;
    private boolean voted;
    private boolean important;
    @Column(length = 15)
    private String mobile;
    @Column(length = 1000)
    private String notes;
    /** A work / demand the voter asked for. */
    @Column(length = 500)
    private String work;
    /** PENDING or DONE. */
    @Column(length = 10)
    private String workStatus;
    private String updatedBy;
    private Instant updatedAt;

    public Long getId() { return id; }
    public Integer getPartNo() { return partNo; }
    public void setPartNo(Integer v) { partNo = v; }
    public Integer getSerialNo() { return serialNo; }
    public void setSerialNo(Integer v) { serialNo = v; }
    public String getEpic() { return epic; }
    public void setEpic(String v) { epic = v; }
    public String getName() { return name; }
    public void setName(String v) { name = v; nameNorm = v == null ? null : v.toUpperCase().replaceAll("\\s+", " ").trim(); }
    public String getNameNorm() { return nameNorm; }
    public String getRelationType() { return relationType; }
    public void setRelationType(String v) { relationType = v; }
    public String getRelativeName() { return relativeName; }
    public void setRelativeName(String v) { relativeName = v; }
    public String getHouseNo() { return houseNo; }
    public void setHouseNo(String v) { houseNo = v; }
    public Integer getAge() { return age; }
    public void setAge(Integer v) { age = v; }
    public String getGender() { return gender; }
    public void setGender(String v) { gender = v; }
    public String getSurname() { return surname; }
    public void setSurname(String v) { surname = v; }
    public String getSection() { return section; }
    public void setSection(String v) { section = v; }
    public String getFamilyId() { return familyId; }
    public void setFamilyId(String v) { familyId = v; }
    public Long getRelativeVoterId() { return relativeVoterId; }
    public void setRelativeVoterId(Long v) { relativeVoterId = v; }
    public boolean isNeedsReview() { return needsReview; }
    public void setNeedsReview(boolean v) { needsReview = v; }
    public String getColor() { return color; }
    public void setColor(String v) { color = v; }
    public boolean isVoted() { return voted; }
    public void setVoted(boolean v) { voted = v; }
    public boolean isImportant() { return important; }
    public void setImportant(boolean v) { important = v; }
    public String getMobile() { return mobile; }
    public void setMobile(String v) { mobile = v; }
    public String getNotes() { return notes; }
    public void setNotes(String v) { notes = v; }
    public String getWork() { return work; }
    public void setWork(String v) { work = v; }
    public String getWorkStatus() { return workStatus; }
    public void setWorkStatus(String v) { workStatus = v; }
    public String getUpdatedBy() { return updatedBy; }
    public void setUpdatedBy(String v) { updatedBy = v; }
    public Instant getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(Instant v) { updatedAt = v; }
}
