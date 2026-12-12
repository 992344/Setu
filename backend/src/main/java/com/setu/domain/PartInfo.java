package com.setu.domain;

import jakarta.persistence.*;

/** Header information of one roll part (booth). */
@Entity
@Table(name = "parts")
public class PartInfo {
    @Id
    private Integer partNo;
    private String assembly;
    private String village;
    @Column(length = 500)
    private String pollingStation;
    @Column(length = 1000)
    private String sections;

    public Integer getPartNo() { return partNo; }
    public void setPartNo(Integer v) { partNo = v; }
    public String getAssembly() { return assembly; }
    public void setAssembly(String v) { assembly = v; }
    public String getVillage() { return village; }
    public void setVillage(String v) { village = v; }
    public String getPollingStation() { return pollingStation; }
    public void setPollingStation(String v) { pollingStation = v; }
    public String getSections() { return sections; }
    public void setSections(String v) { sections = v; }
}
