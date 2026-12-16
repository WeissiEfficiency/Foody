# ADR 0001: Offline-first

Status: angenommen. Gilt weiter: Alle Kernfunktionen laufen lokal ohne Netzwerk; Room ist die Quelle (ADR 0002).
Abgelöst ist der Teil „kein Server, kein Konto“: Seit ADR 0006 gibt es einen optionalen eigenen Sync-Server, seit
ADR 0011 mit einem Konto. Wer ihn nicht verbindet, nutzt Foody wie zu Beginn ohne Konto und ohne Server. Die
Datensätze tragen dafür UUIDs sowie `createdAt` und `updatedAt`.
