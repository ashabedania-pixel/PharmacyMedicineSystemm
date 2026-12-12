package com.scc.model;

public record ActivityLog(int id, int user_id, String username, String actionType, String description, String timestamp) { }