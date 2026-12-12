package com.setu.repo;

import com.setu.domain.PdfImport;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface PdfImportRepository extends JpaRepository<PdfImport, Long> {
    List<PdfImport> findTop20ByOrderByCreatedAtDesc();

    List<PdfImport> findByStatus(PdfImport.Status status);
}
