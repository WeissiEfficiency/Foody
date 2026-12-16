"""
Erzeugt den BLS-Auszug der App aus der amtlichen Excel-Datei des Bundeslebensmittelschlüssels.

Quelle: Max Rubner-Institut (2025): Bundeslebensmittelschlüssel (BLS), Version 4.0,
DOI 10.25826/Data20251217-134202-0, Lizenz CC BY 4.0 (https://blsdb.de/download).

Die Quelldatei liegt außerhalb des Repos in C:/Dev/Foody-Quellen/bls/ (geladen von https://blsdb.de/download).

Aufruf (nur Standardbibliothek):
    python -I -X utf8 werkzeuge/bls_auszug.py C:/Dev/Foody-Quellen/bls/BLS_4_0_2025_DE/BLS_4_0_Daten_2025_DE.xlsx android/core/data/src/main/assets/bls/bls_4_0.tsv

Der Auszug enthält je Lebensmittel nur, was Foody speichert (Regel 41, ADR 0026): Code, Name und die Werte je 100 g der
28 Nährstoffe. Die Spaltenköpfe sind die Schlüssel der Nährstoffe in der App (`Nutrient.schluessel`); die ersten sieben
stehen in der alten Reihenfolge, die neuen dahinter. Fehlende Werte bleiben leer.
"""
import re
import sys
import zipfile
import xml.etree.ElementTree as ET
from decimal import Decimal, InvalidOperation
from pathlib import Path

NS = "{http://schemas.openxmlformats.org/spreadsheetml/2006/main}"

# Spaltenkopf im BLS (Anfang genügt) → Spalte im Auszug, Faktor zur Einheit der App
SPALTEN = [
    ("BLS Code", "code", None),
    ("Lebensmittelbezeichnung", "name", None),
    ("ENERCJ Energie (Kilojoule)", "kj", 1),
    ("PROT625 Protein", "eiweiss", 1),
    ("CHO Kohlenhydrate, verfügbar", "kohlenhydrate", 1),
    ("SUGAR Zucker", "zucker", 1),
    ("FAT Fett", "fett", 1),
    ("FIBT Ballaststoffe", "ballaststoffe", 1),
    ("NACL Salz", "salz", 1),
    ("FASAT Fettsäuren, gesättigt", "gesaettigteFettsaeuren", 1),
    ("ALC Alkohol", "alkohol", 1),
    ("NA Natrium", "natrium", 1),
    ("VITAA Vitamin A", "vitaminA", 1),
    ("VITD Vitamin D", "vitaminD", 1),
    ("VITE Vitamin E", "vitaminE", 1),
    ("VITK Vitamin K", "vitaminK", 1),
    ("THIA Vitamin B1", "vitaminB1", 1),
    ("RIBF Vitamin B2", "vitaminB2", 1),
    ("NIAEQ Niacin", "niacin", 1),
    ("VITB6 Vitamin B6 [µg", "vitaminB6", Decimal("0.001")),  # µg → mg
    ("FOL Folat-Äquivalent", "folat", 1),
    ("VITB12 Vitamin B12", "vitaminB12", 1),
    ("VITC Vitamin C", "vitaminC", 1),
    ("K Kalium", "kalium", 1),
    ("CA Calcium", "calcium", 1),
    ("MG Magnesium", "magnesium", 1),
    ("P Phosphor", "phosphor", 1),
    ("FE Eisen", "eisen", 1),
    ("ZN Zink", "zink", 1),
    ("ID Iodid", "jod", 1),
]


def spalte(ref: str) -> int:
    n = 0
    for ch in re.match(r"[A-Z]+", ref).group(0):
        n = n * 26 + ord(ch) - 64
    return n - 1


def zeilen(xlsx: Path):
    """Zeilen des ersten Blatts als Listen von Texten."""
    with zipfile.ZipFile(xlsx) as z:
        texte = [
            "".join(t.text or "" for t in si.iter(f"{NS}t"))
            for si in ET.parse(z.open("xl/sharedStrings.xml")).getroot().iter(f"{NS}si")
        ]
        for _, el in ET.iterparse(z.open("xl/worksheets/sheet1.xml")):
            if el.tag != f"{NS}row":
                continue
            werte = {}
            for c in el.iter(f"{NS}c"):
                v = c.find(f"{NS}v")
                if v is None:
                    continue
                werte[spalte(c.get("r"))] = texte[int(v.text)] if c.get("t") == "s" else v.text
            el.clear()
            if werte:
                yield [werte.get(i, "") for i in range(max(werte) + 1)]


def zahl(text: str, faktor=1) -> str:
    """Zahl × [faktor] ohne überflüssige Nullen, höchstens drei Nachkommastellen; keine oder negative Angabe → leer."""
    try:
        d = Decimal(text.strip().replace(",", ".")) * faktor
    except InvalidOperation:
        return ""
    if d < 0:
        return ""
    d = d.quantize(Decimal("0.001")).normalize()
    return format(d, "f")


def main(xlsx: Path, ziel: Path) -> None:
    it = zeilen(xlsx)
    kopf = next(it)
    index = []
    for anfang, _, _ in SPALTEN:
        treffer = [i for i, k in enumerate(kopf) if k.startswith(anfang)]
        if len(treffer) != 1:
            sys.exit(f"Spalte im BLS nicht eindeutig: {anfang} ({len(treffer)} Treffer)")
        index.append(treffer[0])
    ausgabe = []
    for z in it:
        z += [""] * (max(index) + 1 - len(z))
        code, name = z[index[0]].strip(), " ".join(z[index[1]].split())
        if not code or not name:
            continue
        ausgabe.append([code, name.replace("\t", " ")] + [zahl(z[i], f) for i, (_, _, f) in zip(index[2:], SPALTEN[2:])])
    ausgabe.sort(key=lambda r: r[0])
    ziel.parent.mkdir(parents=True, exist_ok=True)
    with open(ziel, "w", encoding="utf-8", newline="\n") as f:
        f.write("# Max Rubner-Institut (2025): Bundeslebensmittelschlüssel (BLS), Version 4.0; CC BY 4.0; "
                "Auszug, Werte je 100 g\n")
        f.write("\t".join(s for _, s, _ in SPALTEN) + "\n")
        for r in ausgabe:
            f.write("\t".join(r) + "\n")
    print(f"{len(ausgabe)} Lebensmittel -> {ziel}")


if __name__ == "__main__":
    if len(sys.argv) != 3:
        sys.exit(__doc__)
    main(Path(sys.argv[1]), Path(sys.argv[2]))
