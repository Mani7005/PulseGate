package com.pulsegate.rail.view;

import java.util.List;

public record TrainResult(String number, String name,
                          String fromCode, String fromName, String toCode, String toName,
                          String departs, String arrives, String duration, boolean nextDay,
                          int distanceKm, String runningDays,
                          String journeyDay, List<ClassAvailability> classes) {}
