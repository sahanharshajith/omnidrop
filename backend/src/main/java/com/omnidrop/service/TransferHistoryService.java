package com.omnidrop.service;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.omnidrop.config.OmniDropProperties;
import com.omnidrop.model.TransferHistoryRecord;
import com.omnidrop.model.TransferProgress;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

/**
 * Persists a bounded log of finished/failed/interrupted transfers to disk.
 */
@Service
public class TransferHistoryService {

    private static final Logger log = LoggerFactory.getLogger(TransferHistoryService.class);
    private static final int MAX_RECORDS = 200;

    private final File historyFile;
    private final ObjectMapper objectMapper = new ObjectMapper();
    private final List<TransferHistoryRecord> records = new ArrayList<>();

    public TransferHistoryService(OmniDropProperties properties) {
        File dir = new File(properties.getStorage().getCheckpointsDir());
        if (!dir.exists()) {
            dir.mkdirs();
        }
        this.historyFile = new File(dir, "transfer-history.json");
        loadFromDisk();
    }

    public synchronized void record(TransferProgress progress) {
        if (progress == null || progress.getTransferId() == null) {
            return;
        }
        records.removeIf(r -> progress.getTransferId().equals(r.getTransferId())
                && progress.getRole() != null
                && progress.getRole().equals(r.getRole()));
        records.add(0, TransferHistoryRecord.fromProgress(progress));
        if (records.size() > MAX_RECORDS) {
            records.subList(MAX_RECORDS, records.size()).clear();
        }
        saveToDisk();
    }

    public synchronized List<TransferHistoryRecord> getHistory() {
        return new ArrayList<>(records);
    }

    public synchronized void clearHistory() {
        records.clear();
        saveToDisk();
    }

    private void loadFromDisk() {
        if (!historyFile.isFile()) {
            return;
        }
        try {
            List<TransferHistoryRecord> loaded = objectMapper.readValue(
                    historyFile, new TypeReference<List<TransferHistoryRecord>>() {});
            if (loaded != null) {
                records.addAll(loaded);
            }
        } catch (IOException e) {
            log.warn("Could not read transfer history file {}: {}", historyFile.getName(), e.getMessage());
        }
    }

    private void saveToDisk() {
        try {
            objectMapper.writeValue(historyFile, records);
        } catch (IOException e) {
            log.warn("Could not persist transfer history: {}", e.getMessage());
        }
    }
}
