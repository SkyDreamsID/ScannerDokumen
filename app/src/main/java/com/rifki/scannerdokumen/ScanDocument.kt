package com.rifki.scannerdokumen

import java.util.UUID

data class ScanDocument(
    val id: String = UUID.randomUUID().toString(),
    val name: String,
    val createdAt: Long = System.currentTimeMillis(),
    val pages: List<ScanPage> = emptyList(),
)
