package com.setu.repo;

import com.setu.domain.Voter;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;

import java.util.List;
import java.util.Optional;

public interface VoterRepository extends JpaRepository<Voter, Long>, JpaSpecificationExecutor<Voter> {
    Optional<Voter> findByEpic(String epic);
    List<Voter> findByPartNoAndSerialNo(Integer partNo, Integer serialNo);
    List<Voter> findByFamilyIdOrderBySerialNo(String familyId);
    List<Voter> findByRelativeVoterId(Long relativeVoterId);
    List<Voter> findByPartNoOrderBySerialNo(Integer partNo);

    @Query("select v.color, count(v) from Voter v group by v.color")
    List<Object[]> countByColor();
}
