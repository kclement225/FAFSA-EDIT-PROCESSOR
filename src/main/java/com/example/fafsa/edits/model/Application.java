package com.example.fafsa.edits.model;

/** A FAFSA application as submitted. Every field may be null; rules decide what is required. */
public record Application(
        StudentInfo studentInfo,
        DependencyStatus dependencyStatus,
        MaritalStatus maritalStatus,
        SpouseInfo spouseInfo,
        Household household,
        Income income,
        String stateOfResidence) {}
