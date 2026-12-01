package com.pulsegate.web;

public record CurrentUser(String email, String fullName, String firstName, boolean admin) {}
