package com.relieflink.dto;

public record VolunteerDashboardDTO(

    long totalTasks,
    long assignedTasks,
    long acceptedTasks,
    long pickedUpTasks,
    long deliveredTasks,
    long confirmedTasks,
    long overdueTasks

) {}