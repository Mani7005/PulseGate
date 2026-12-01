package com.pulsegate.booking;

/** The four booking strategies, selectable per request so they can be benchmarked side by side. */
public enum BookingMode {
    NAIVE,        // broken on purpose: check-then-act race
    PESSIMISTIC,  // SELECT ... FOR UPDATE row lock
    OPTIMISTIC,   // @Version check + retry
    REDIS         // atomic Lua reservation in Redis + atomic DB decrement as safety net
}
