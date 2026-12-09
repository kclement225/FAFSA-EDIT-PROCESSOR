package com.example.fafsa.edits.model;

import java.time.LocalDate;

public record StudentInfo(String firstName, String lastName, String ssn, LocalDate dateOfBirth) {}
