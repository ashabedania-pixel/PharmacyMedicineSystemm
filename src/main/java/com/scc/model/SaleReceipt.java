package com.scc.model;

public record SaleReceipt(int saleId, String saleDate, String customerName, String medicineName,
                          int quantity, double unitPrice, double total) { }