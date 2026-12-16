# ADR 0002: Room als Single Source of Truth

Status: angenommen. Die UI liest ausschließlich Flows aus Room. Externe Daten (Open Food Facts seit ADR 0008, der
BLS-Auszug seit ADR 0018) werden erst beim Übernehmen zu lokalen Datensätzen und tragen ihre Quelle mit
(`nutrientSource`, etwa „Open Food Facts“ oder „BLS 4.0 (MRI): <Name>“).
