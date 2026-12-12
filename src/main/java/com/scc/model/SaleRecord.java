package com.scc.model;

public record SaleRecord(int id, String saleDate, String cashierName, String customerName,
                         String medicineName, int quantity, double unitPrice, double total, String status) { }