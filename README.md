# E-Rechnung for Desktop (Java Swing)

[![Java CI](https://github.com/javadev/erechnungj/actions/workflows/maven.yml/badge.svg)](https://github.com/javadev/erechnungj/actions/workflows/maven.yml)

E-Rechnung is a desktop app for German e-invoicing. You can create XRechnung invoices for other German businesses, receive and check incoming XML or ZUGFeRD PDFs, and archive the original files for the legally required eight years. The app is built for the business e-invoicing rules that start on 1 January 2027, and it pays special attention to farms that are paid through credit notes their buyers write (self-billing).

This is the Java version of the [E-Rechnung web app](https://erechnungj.github.io). The whole application is one Java file with one library, [underscore-java](https://github.com/javadev/underscore-java), for JSON.

## Quick Start

🥛 **Try it instantly:** Start the app, open **Empfangen** (Receive) and load the sample dairy milk-payment credit note.

## Features

### 📊 Visual Elements

- A dashboard with a live countdown to the next deadline (1 January 2027, then 1 January 2028) and a progress ring.
- A status message that reads your 2026 turnover and tells you whether you must issue e-invoices from 2027 or from 2028.
- Summary tiles for outgoing documents, incoming documents, total volume, and the latest archive date. Info cards explain the key rules.
- A clean, printable invoice view built directly from the XML. Page breaks avoid cutting through text.
- An XML viewer with syntax highlighting.

### 🎮 Interactive Features

- **Create:** Issue an invoice (type 380), a self-billed credit note (type 389), or a correction (type 381). Line items support pieces, kg, t, l, hours, days, ha, m², and lump sum, with VAT rates of 19%, 7%, or 0%. Totals update as you type.
- **Required-field check:** A live checklist flags a missing or invalid VAT ID or IBAN, a missing email address, a missing seller phone (XRechnung rule BR-DE-2), incomplete addresses, missing or invalid dates, duplicate document numbers, and incomplete or invalid line items.
- **Self-billing (type 389):** The seller and buyer swap automatically. The seller's VAT ID and IBAN are used, and the note "Gutschrift" is added.
- **Send:** Creates and archives the XRechnung XML, asks where to save the file, and opens a pre-filled email if a mail program is available.
- **Receive:** Drag and drop an XML file or a ZUGFeRD/Factur-X PDF, or click to choose one. The app checks line totals, VAT per rate, the grand total, required data, and the profile.
- **Archive:** Stores the original file byte for byte, with a SHA-256 fingerprint and a retention date. **Verify integrity** recalculates the fingerprint at any time. Individual documents can't be deleted in the app.
- **Business partners:** Add, edit, and delete partners, each with a default buyer reference (Leitweg-ID).
- **Backup:** Export and import all data as JSON. Backups use the same field names as the web version.
- **Reset:** Deletes all data, **including the archive**, after a confirmation.

### 🌐 Languages

Switch between **German (DE, default)**, **English (EN)**, and **Ukrainian (UA)** without losing your data. Standard texts in the generated XML, such as "Gutschrift" and the payment terms, always stay in German.

### 💾 Data Storage

All data stays on your computer in one file:

| System | Location |
|--------|----------|
| Windows | `C:\Users\<name>\.einvoice\state.json` |
| macOS | `/Users/<name>/.einvoice/state.json` |
| Linux | `/home/<name>/.einvoice/state.json` |

The file contains company details, business partners, the current draft, archived documents with their originals, the document counter, and the language setting. Changes are saved automatically about half a second after you stop typing. If the file can't be read, the app renames it to `state.unreadable-<time>.json` and starts with the default data.

The file is not encrypted.

### 🖥️ Window Layout

The app has a sidebar and a scrollable content area. Forms and tiles use fewer columns in narrower windows. The minimum window size is 960 × 600.

### ⌨️ Keyboard Shortcuts

| Key | Action |
|-----|--------|
| `Tab` | Move to the next field or button |
| `Space` | Activate the selected button |
| `Esc` | Close the open document or XML dialog |

Opening a document from a list and choosing a file in the drop area currently require a mouse.

## Requirements

- Java 17 or newer (a JDK if you compile it yourself)
- `com.github.javadev:underscore` from [Maven Central](https://central.sonatype.com/artifact/com.github.javadev/underscore)
- A graphical desktop

## Installation

1. Clone the repository:
   ```bash
   git clone https://github.com/javadev/erechnungj.git
   ```
2. Download the underscore-java JAR and save it as `underscore.jar` in the folder that contains `EInvoiceApp.java`.
3. Open a terminal in that folder, then compile and start the app.

   **Linux and macOS**
   ```bash
   javac -encoding UTF-8 -d out -cp EInvoiceApp.java
   java -cp "out" com.github.erechnungj.EInvoiceApp
   ```

   **Windows**
   ```bat
   javac -encoding UTF-8 -d out -cp EInvoiceApp.java
   java -cp "out" com.github.erechnungj.EInvoiceApp
   ```

## Usage

1. Open **Einstellungen** (Settings) and replace the demo data with your company details, VAT ID, IBAN, contact phone, and total 2026 turnover.
2. Add your business partners, or use the demo partners.
3. Open **Erstellen** (Create), choose a document type and partner, and add line items.
4. Once the checklist shows that everything is complete, select **Senden** (Send). Save the XML and attach it to the email that opens.
5. Use **Empfangen** (Receive) to import incoming e-invoices, then select **Unverändert archivieren** (Archive unchanged).
6. Open any document under **Belege** (Documents) to view, print, save, or verify it.

Dates can be entered as `31.12.2026`, `31/12/2026`, or `2026-12-31`.

### Document Types

| Code | Type | Issued by | Number prefix |
|------|------|-----------|---------------|
| `380` | Commercial invoice | Seller | `RE-YYYY-0001` |
| `389` | Self-billed credit note | Buyer, on the seller's behalf | `GS-YYYY-0001` |
| `381` | Credit note / correction | Seller | `KR-YYYY-0001` |

### Supported Import Formats

| Format | Syntax | Notes |
|--------|--------|-------|
| XRechnung | UN/CEFACT CII | Read and created by the app |
| XRechnung / Peppol | OASIS UBL 2.1 (Invoice, CreditNote) | Read and checked |
| ZUGFeRD 2.x / Factur-X | PDF/A-3 with embedded CII | The XML is pulled out of the PDF |

A plain PDF without embedded XML is rejected, because it is not an e-invoice.

### Generated XML

The app creates **XRechnung 3.0** files in CII syntax, designed to follow **EN 16931**. They include:

- Specification and business process identifiers
- Seller contact and electronic addresses (email)
- VAT IDs, delivery date, and payment terms
- SEPA credit transfer details (payment means code `58`, IBAN, and optionally BIC)
- A VAT breakdown per rate, with category `S`, or `E` with an exemption reason for 0%

### Retention

Each archived document is marked for retention until 31 December of the issue year plus eight years. For example, an invoice dated 2027 is kept until 31.12.2035. The fingerprint is calculated from the exact original bytes, so even a one-character change is detected.

## Tests

The JUnit 4 tests are in `EInvoiceAppTest.java`. They use a temporary home folder, so your real data is not touched.

With `junit-4.13.2.jar`, `hamcrest-core-1.3.jar`, and both Java files in one folder:

```bash
CP="out:junit-4.13.2.jar:hamcrest-core-1.3.jar"
javac -encoding UTF-8 -d out -cp "$CP" EInvoiceApp.java EInvoiceAppTest.java
java -cp "$CP" org.junit.runner.JUnitCore com.github.erechnungj.EInvoiceAppTest
```

On Windows, write the paths directly in each command and separate them with `;`.

- The interface tests open and close real windows. They are skipped if no display is available. On a Linux build server, use `xvfb-run`.
- The successful sending test is skipped if it would open your mail program. Enable it with `-Deinvoice.test.mail=true`.
- Printing is not tested automatically.

## Limitations

- **No direct sending:** You have to attach the XML to the email yourself. For automated delivery, connect a Peppol access point or an email backend.
- **Not an audit-proof archive:** The local data file is not a GoBD-compliant archive. It can be changed or deleted outside the app. Save the originals regularly in your archive system.
- **Run the official validator:** Check generated files with the official KoSIT validator before using them in production.
- **Not yet supported:** Discounts and surcharges, partial invoices, and VAT rates other than 19, 7, and 0%.
- **One window at a time:** Running several copies of the app at once can overwrite changes, because they share the same data file.
- **Not tax advice:** Check your obligations with a tax advisor.

## Technologies

- **Java Swing and Java2D** for the interface, icons, countdown ring, and printing
- **underscore-java** for reading and writing JSON
- **BigDecimal** for amounts and VAT calculations
- **Java DOM parser** for CII and UBL invoices, with DOCTYPE declarations blocked
- **java.util.zip.Inflater** to pull embedded XML out of ZUGFeRD PDFs
- **MessageDigest** for SHA-256 fingerprints
- **JUnit 4** for tests

## License

MIT
