package com.example.fafsa.edits.api;

import com.example.fafsa.edits.model.Application;
import java.util.List;

public record BatchRequest(List<Application> applications) {}
