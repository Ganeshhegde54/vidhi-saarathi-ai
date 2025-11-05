package com.vidhi.saarathi.dto;

public class AnalyzeResponse {
    public boolean success;
    public String analysis;
    public String model;
    public String keyUsed;
    public int totalAttempts;
    public long requestTime;
    public int retryCount;
    public String timestamp;
    public String error;

    public AnalyzeResponse() {}
}
