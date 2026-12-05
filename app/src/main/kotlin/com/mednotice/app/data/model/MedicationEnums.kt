package com.mednotice.app.data.model

enum class MedicationType(val label: String) {
  SCHEDULED("Scheduled"),
  AS_NEEDED("As Needed"),
}

enum class MedicationForm(val label: String) {
  TABLET("Tablet"),
  CAPSULE("Capsule"),
  LIQUID("Liquid"),
  DROPS("Drops"),
  INJECTION("Injectable"),
  OTHER("Other"),
}

enum class DoseStatus(val label: String) {
  TAKEN("Taken"),
  SKIPPED("Skipped"),
}

enum class DoseSource(val label: String) {
  SCHEDULED("Scheduled"),
  AS_NEEDED("As Needed"),
  MANUAL_ADHOC("Manual"),
}
