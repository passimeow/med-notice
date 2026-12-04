package com.mednotice.app.ui.components

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.LocalDrink
import androidx.compose.material.icons.rounded.Medication
import androidx.compose.material.icons.rounded.Science
import androidx.compose.material.icons.rounded.Vaccines
import androidx.compose.material.icons.rounded.WaterDrop
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import com.mednotice.app.data.model.MedicationForm

object MedTagPalette {
  val colors: List<Color> = listOf(
    Color(0xFF007979), // Clinical Teal
    Color(0xFFD95D39), // Warm Coral (e.g., Advil)
    Color(0xFF3E63DD), // Calm Cobalt
    Color(0xFF2E8B57), // Botanical Emerald
    Color(0xFF7B4EA3), // Soft Plum
    Color(0xFFC57B00), // Amber Gold
  )

  fun colorFor(index: Int): Color = colors[index.floorMod(colors.size)]

  private fun Int.floorMod(size: Int): Int = ((this % size) + size) % size
}

fun MedicationForm.icon(): ImageVector = when (this) {
  MedicationForm.TABLET -> Icons.Rounded.Medication
  MedicationForm.CAPSULE -> Icons.Rounded.Medication
  MedicationForm.LIQUID -> Icons.Rounded.Science
  MedicationForm.DROPS -> Icons.Rounded.WaterDrop
  MedicationForm.INJECTION -> Icons.Rounded.Vaccines
  MedicationForm.OTHER -> Icons.Rounded.LocalDrink
}
