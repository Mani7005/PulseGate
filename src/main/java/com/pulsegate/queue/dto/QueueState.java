package com.pulsegate.queue.dto;

public enum QueueState {
    WAITING,       // in line
    ADMITTED,      // reached the front; holds a short-lived admission token
    NOT_IN_QUEUE   // never joined, already booked, or the token expired
}
