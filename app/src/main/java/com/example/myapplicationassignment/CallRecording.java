package com.example.myapplicationassignment;

public class CallRecording {
    private final String startTime;
    private final String endTime;
    private final String duration;
    private final String phoneNumber;
    private final String callType;
    private final String filePath;

    public CallRecording(String startTime, String endTime, String duration, String phoneNumber, String callType, String filePath) {
        this.startTime = startTime;
        this.endTime = endTime;
        this.duration = duration;
        this.phoneNumber = phoneNumber;
        this.callType = callType;
        this.filePath = filePath;
    }

    public String getStartTime() {
        return startTime;
    }

    public String getEndTime() {
        return endTime;
    }

    public String getDuration() {
        return duration;
    }

    public String getPhoneNumber() {
        return phoneNumber;
    }

    public String getCallType() {
        return callType;
    }

    public String getFilePath() {
        return filePath;
    }
}
