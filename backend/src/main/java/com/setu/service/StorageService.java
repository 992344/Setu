package com.setu.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;

/** Keeps a copy of every uploaded PDF in Supabase Storage. Failures are logged, never fatal. */
@Service
public class StorageService {
    private static final Logger log = LoggerFactory.getLogger(StorageService.class);

    private final String url;
    private final String key;
    private final String bucket;
    private final RestClient http = RestClient.create();

    public StorageService(@Value("${setu.supabase.url:}") String url,
                          @Value("${setu.supabase.secret-key:}") String key,
                          @Value("${setu.supabase.bucket:Voter-pdfs}") String bucket) {
        this.url = url.endsWith("/") ? url.substring(0, url.length() - 1) : url;
        this.key = key;
        this.bucket = bucket;
    }

    public boolean enabled() {
        return !url.isBlank() && !key.isBlank();
    }

    /** @return the stored object path, or null when storage is not configured or the upload failed */
    public String upload(String objectName, byte[] bytes) {
        if (!enabled()) return null;
        try {
            http.post()
                    .uri(url + "/storage/v1/object/" + bucket + "/" + objectName)
                    .header("apikey", key)
                    .header("x-upsert", "true")
                    .contentType(MediaType.APPLICATION_PDF)
                    .body(bytes)
                    .retrieve()
                    .toBodilessEntity();
            return bucket + "/" + objectName;
        } catch (Exception e) {
            log.warn("Could not store PDF in Supabase: {}", e.getMessage());
            return null;
        }
    }
}
