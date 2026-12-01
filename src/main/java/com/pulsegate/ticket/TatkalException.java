package com.pulsegate.ticket;

import org.springframework.http.HttpStatus;

/** A booking rule said no. The code lets the browser react (e.g. show a countdown for NOT_OPEN). */
public class TatkalException extends RuntimeException {

    public enum Code {
        NOT_OPEN, DEPARTED, SOLD_OUT, NOT_ENOUGH_SEATS, ALREADY_BOOKED,
        INVALID_PASSENGERS, TURN_EXPIRED, ALREADY_CANCELLED, NOT_FOUND
    }

    private final Code code;
    private final HttpStatus status;

    private TatkalException(Code code, HttpStatus status, String message) {
        super(message);
        this.code = code;
        this.status = status;
    }

    public Code getCode() { return code; }
    public HttpStatus getStatus() { return status; }

    public static TatkalException notOpen(String when) {
        return new TatkalException(Code.NOT_OPEN, HttpStatus.CONFLICT, "Tatkal booking for this class opens at " + when + ".");
    }
    public static TatkalException departed() {
        return new TatkalException(Code.DEPARTED, HttpStatus.CONFLICT, "This train has already departed.");
    }
    public static TatkalException soldOut() {
        return new TatkalException(Code.SOLD_OUT, HttpStatus.CONFLICT, "All Tatkal berths in this class are sold out.");
    }
    public static TatkalException notEnough(long left) {
        return new TatkalException(Code.NOT_ENOUGH_SEATS, HttpStatus.CONFLICT,
                "Only " + left + " berth" + (left == 1 ? " is" : "s are") + " left. Remove passengers and try again.");
    }
    public static TatkalException alreadyBooked() {
        return new TatkalException(Code.ALREADY_BOOKED, HttpStatus.CONFLICT,
                "You already have a confirmed Tatkal ticket for this train and class.");
    }
    public static TatkalException invalidPassengers(String why) {
        return new TatkalException(Code.INVALID_PASSENGERS, HttpStatus.BAD_REQUEST, why);
    }
    public static TatkalException turnExpired() {
        return new TatkalException(Code.TURN_EXPIRED, HttpStatus.FORBIDDEN,
                "Your turn has ended. Join the queue again to get a new place.");
    }
    public static TatkalException alreadyCancelled() {
        return new TatkalException(Code.ALREADY_CANCELLED, HttpStatus.CONFLICT, "This ticket is already cancelled.");
    }
    public static TatkalException notFound(String what) {
        return new TatkalException(Code.NOT_FOUND, HttpStatus.NOT_FOUND, what);
    }
}
