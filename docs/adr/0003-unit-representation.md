# ADR 0003: Mengendarstellung

Status: angenommen. Mengen sind `BigDecimal` in der Basiseinheit ihrer Dimension und werden in Room als Text
gespeichert, damit keine Rundungsfehler entstehen. Es gibt fünf Dimensionen (`Dimension` in `Units.kt`): Masse (g),
Volumen (ml), Anzahl (Stück), Packung (Pck.) und Dose. Packung und Dose sind eigene Dimensionen, weil „1 Pck. Hefe“
etwas anderes ist als „1 Stück Hefe“ und auf der Einkaufsliste „2 Dosen“ stehen soll. Zwischen Dimensionen wird nur
über Dichte, Stück-, Packungs- oder Dosengewicht der Zutat umgerechnet (`ConversionInfo`).
