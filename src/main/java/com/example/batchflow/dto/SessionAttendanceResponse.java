package com.example.batchflow.dto;

import java.time.LocalDate;
import java.time.LocalTime;

import com.example.batchflow.enums.AttendanceStatus;

import lombok.Data;

@Data
public class SessionAttendanceResponse {
    private Long sessionId;
    private String title;
    private LocalDate date;
    private LocalTime startTime;
    private LocalTime endTime;
    private AttendanceStatus attendanceStatus;
}