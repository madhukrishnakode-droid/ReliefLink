package com.relieflink.dto;

public record CoordinatorDashboardDTO(

    long totalNeeds,
    long openNeeds,
    long availableOffers,
    long allocatedResources,
    long overdueTasks,
    long fulfilledNeeds,
    long partiallyFulfilledNeeds,
    long verifiedDeliveries,
    double fulfilmentRate

) {}