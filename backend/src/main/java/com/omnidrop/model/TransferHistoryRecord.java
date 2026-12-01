package com.omnidrop.model;

/**
 * Persisted audit record for completed, failed, or interrupted transfers.
 */
public class TransferHistoryRecord {

    private String transferId;
    private String role;
    private String fileName;
    private long totalBytes;
    private long bytesTransferred;
    private String peerName;
    private String peerIp;
    private TransferState state;
    private String errorMessage;
    private long timestamp;

    public TransferHistoryRecord() {}

    public static TransferHistoryRecord fromProgress(TransferProgress progress) {
        TransferHistoryRecord record = new TransferHistoryRecord();
        record.setTransferId(progress.getTransferId());
        record.setRole(progress.getRole());
        record.setFileName(progress.getFileName());
        record.setTotalBytes(progress.getTotalBytes());
        record.setBytesTransferred(progress.getBytesTransferred());
        record.setPeerName(progress.getPeerName());
        record.setPeerIp(progress.getPeerIp());
        record.setState(progress.getState());
        record.setErrorMessage(progress.getErrorMessage());
        record.setTimestamp(System.currentTimeMillis());
        return record;
    }

    public String getTransferId() {
        return transferId;
    }

    public void setTransferId(String transferId) {
        this.transferId = transferId;
    }

    public String getRole() {
        return role;
    }

    public void setRole(String role) {
        this.role = role;
    }

    public String getFileName() {
        return fileName;
    }

    public void setFileName(String fileName) {
        this.fileName = fileName;
    }

    public long getTotalBytes() {
        return totalBytes;
    }

    public void setTotalBytes(long totalBytes) {
        this.totalBytes = totalBytes;
    }

    public long getBytesTransferred() {
        return bytesTransferred;
    }

    public void setBytesTransferred(long bytesTransferred) {
        this.bytesTransferred = bytesTransferred;
    }

    public String getPeerName() {
        return peerName;
    }

    public void setPeerName(String peerName) {
        this.peerName = peerName;
    }

    public String getPeerIp() {
        return peerIp;
    }

    public void setPeerIp(String peerIp) {
        this.peerIp = peerIp;
    }

    public TransferState getState() {
        return state;
    }

    public void setState(TransferState state) {
        this.state = state;
    }

    public String getErrorMessage() {
        return errorMessage;
    }

    public void setErrorMessage(String errorMessage) {
        this.errorMessage = errorMessage;
    }

    public long getTimestamp() {
        return timestamp;
    }

    public void setTimestamp(long timestamp) {
        this.timestamp = timestamp;
    }
}
