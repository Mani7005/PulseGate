package com.pulsegate.ticket.dto;

public record PassengerView(int number, String name, int age, String gender,
                            String coach, Integer berthNo, String berthType) {}
